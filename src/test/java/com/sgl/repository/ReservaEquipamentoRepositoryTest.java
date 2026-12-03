package com.sgl.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ReservaEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusReserva;

/** Consulta de sobreposição das reservas com banco real (H2); tudo é desfeito ao fim. */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
@Transactional
class ReservaEquipamentoRepositoryTest {

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ReservaEquipamentoRepository reservaRepository;

    private static LocalDateTime t(String hora) {
        return LocalDateTime.parse("2026-12-03T" + hora);
    }

    @Test
    void sobreposicaoIgnoraEncostadasECanceladas() {
        Unidade unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Reserva")
                .sigla("UR-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(930001).build());
        Laboratorio lab = laboratorioRepository.saveAndFlush(
                Laboratorio.builder().unidade(unidade).nome("Lab Reserva").ativo(true).build());
        Equipamento e = equipamentoRepository.saveAndFlush(Equipamento.builder().laboratorio(lab).nome("Espectro").build());
        Usuario u = new Usuario();
        u.setNome("Pessoa");
        u.setPerfil(Perfil.TECNICO); // perfil legado ainda exigido nos fixtures
        u.setUnidade(unidade);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        u = usuarioRepository.saveAndFlush(u);
        reservaRepository.saveAndFlush(ReservaEquipamento.builder().equipamento(e).usuario(u)
                .inicio(t("09:00")).fim(t("10:00")).status(StatusReserva.ATIVA).build());
        reservaRepository.saveAndFlush(ReservaEquipamento.builder().equipamento(e).usuario(u)
                .inicio(t("11:00")).fim(t("12:00")).status(StatusReserva.CANCELADA).build());

        assertFalse(reservaRepository.existsSobreposicao(e.getId(), t("10:00"), t("10:30")), "encostada não sobrepõe");
        assertTrue(reservaRepository.existsSobreposicao(e.getId(), t("09:30"), t("10:30")));
        assertFalse(reservaRepository.existsSobreposicao(e.getId(), t("11:00"), t("11:30")), "cancelada não conta");
        assertEquals(1, reservaRepository.findAtivasNoPeriodo(e.getId(), t("07:30"), t("17:00")).size());
    }
}
