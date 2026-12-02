package com.sgl.service.reservas;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.dto.request.ReservaRequestDTO;
import com.sgl.exception.ConflitoException;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.CategoriaCargo;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.ReservaEquipamentoRepository;
import com.sgl.repository.UnidadeRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.tenant.TenantContext;

/**
 * Duas pessoas reservando o MESMO horário ao mesmo tempo, com banco real (H2) e transações de
 * verdade (sem @Transactional no teste): só uma reserva pode ser gravada; a outra recebe conflito.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
class ReservaConcorrenciaTest {

    @Autowired private ReservaEquipamentoService service;
    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ReservaEquipamentoRepository reservaRepository;

    private final List<Runnable> limpeza = new ArrayList<>();

    @AfterEach
    void limpar() {
        reservaRepository.deleteAll();
        for (int i = limpeza.size() - 1; i >= 0; i--) {
            limpeza.get(i).run();
        }
    }

    private Usuario pessoa(Unidade unidade, String nome) {
        Usuario u = new Usuario();
        u.setNome(nome);
        u.setPerfil(Perfil.TECNICO); // perfil legado ainda exigido nos fixtures
        u.setUnidade(unidade);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        Usuario salvo = usuarioRepository.saveAndFlush(u);
        limpeza.add(() -> usuarioRepository.deleteById(salvo.getId()));
        return salvo;
    }

    @Test
    void duasReservasSimultaneasSoUmaGrava() throws Exception {
        Unidade unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Conc")
                .sigla("UC-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(940001).build());
        limpeza.add(() -> unidadeRepository.deleteById(unidade.getId()));
        Laboratorio lab = laboratorioRepository.saveAndFlush(Laboratorio.builder().unidade(unidade).nome("Lab Conc").ativo(true).build());
        limpeza.add(() -> laboratorioRepository.deleteById(lab.getId()));
        Equipamento e = equipamentoRepository.saveAndFlush(Equipamento.builder().laboratorio(lab).nome("Espectro").reservavel(true).build());
        limpeza.add(() -> equipamentoRepository.deleteById(e.getId()));
        List<Usuario> pessoas = List.of(pessoa(unidade, "Ana"), pessoa(unidade, "Bruno"));

        // Próxima segunda-feira, 08:00–09:00 (sempre no futuro e dentro da janela de 60 dias).
        LocalDate segunda = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        ReservaRequestDTO dto = new ReservaRequestDTO();
        dto.setInicio(LocalDateTime.of(segunda, java.time.LocalTime.of(8, 0)));
        dto.setFim(LocalDateTime.of(segunda, java.time.LocalTime.of(9, 0)));

        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<String>> resultados = new ArrayList<>();
        for (Usuario p : pessoas) {
            resultados.add(pool.submit(() -> {
                // Sessão e unidade vivem em ThreadLocal: cada thread define as suas.
                TenantContext.definir(unidade.getPublicId());
                SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        new AuthenticatedUser(p.getPublicId(), Set.of(), CategoriaCargo.TECNICO, Set.of(),
                                SituacaoUsuario.ATIVO, unidade.getPublicId()), null, List.of()));
                largada.await();
                try {
                    service.reservar(e.getPublicId(), dto);
                    return "ok";
                } catch (ConflitoException conflito) {
                    return "conflito";
                } finally {
                    TenantContext.limpar();
                    SecurityContextHolder.clearContext();
                }
            }));
        }
        largada.countDown();
        List<String> saidas = new ArrayList<>();
        for (Future<String> f : resultados) {
            saidas.add(f.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertEquals(1, saidas.stream().filter("ok"::equals).count(), saidas.toString());
        assertEquals(1, saidas.stream().filter("conflito"::equals).count(), saidas.toString());
        assertEquals(1, reservaRepository.findAtivasNoPeriodo(e.getId(), dto.getInicio(), dto.getFim()).size());
    }
}
