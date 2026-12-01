package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.dto.response.NotificacaoResponseDTO;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Notificacao;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.repository.NotificacaoRepository;
import com.sgl.repository.UnidadeRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;

/** Real H2 and repositories; the session user is set through the SecurityContext like in production. */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
@Transactional
class NotificacaoServiceTest {

    @Autowired private NotificacaoService service;
    @Autowired private NotificacaoRepository notificacaoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private UnidadeRepository unidadeRepository;

    private Usuario logado;
    private Usuario outro;

    @BeforeEach
    void setUp() {
        Unidade unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Notif Svc")
                .sigla("NS-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(940001).build());
        logado = novoUsuario(unidade);
        outro = novoUsuario(unidade);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(logado.getPublicId(), Set.of(PapelSistema.GESTOR), null, Set.of(),
                        SituacaoUsuario.ATIVO, unidade.getPublicId()),
                null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Usuario novoUsuario(Unidade unidade) {
        Usuario u = new Usuario();
        u.setNome("Usuário");
        u.setPerfil(Perfil.GESTOR);
        u.setUnidade(unidade);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        return usuarioRepository.saveAndFlush(u);
    }

    private Notificacao notificar(Usuario destinatario, String titulo, LocalDateTime criadaEm, LocalDateTime lidaEm) {
        return notificacaoRepository.saveAndFlush(Notificacao.builder().destinatario(destinatario)
                .titulo(titulo).mensagem("msg").criadaEm(criadaEm).lidaEm(lidaEm).build());
    }

    @Test
    void listaSoAsDoUsuarioLogadoMaisRecentesPrimeiro() {
        LocalDateTime base = LocalDateTime.of(2026, 1, 1, 10, 0);
        notificar(logado, "antiga", base, null);
        notificar(logado, "nova", base.plusDays(1), null);
        notificar(outro, "alheia", base.plusDays(2), null);

        List<NotificacaoResponseDTO> lista = service.listar(false, 0, 20);

        assertEquals(List.of("nova", "antiga"), lista.stream().map(NotificacaoResponseDTO::titulo).toList());
    }

    @Test
    void somenteNaoLidasFiltra() {
        LocalDateTime base = LocalDateTime.of(2026, 1, 1, 10, 0);
        notificar(logado, "lida", base, base.plusHours(1));
        notificar(logado, "pendente", base.plusDays(1), null);

        List<NotificacaoResponseDTO> lista = service.listar(true, 0, 20);

        assertEquals(1, lista.size());
        assertEquals("pendente", lista.get(0).titulo());
        assertFalse(lista.get(0).lida());
    }

    @Test
    void marcarNotificacaoDeOutroUsuarioDa404() {
        Notificacao alheia = notificar(outro, "alheia", LocalDateTime.now(), null);

        assertThrows(ResourceNotFoundException.class, () -> service.marcarComoLida(alheia.getPublicId()));
        assertEquals(1, notificacaoRepository.countByDestinatarioPublicIdAndLidaEmIsNull(outro.getPublicId()));
    }

    @Test
    void marcarComoLidaGravaALeitura() {
        Notificacao propria = notificar(logado, "propria", LocalDateTime.now(), null);

        service.marcarComoLida(propria.getPublicId());

        assertTrue(notificacaoRepository.findById(propria.getId()).orElseThrow().getLidaEm() != null);
        assertEquals(0, service.contarNaoLidas());
    }

    @Test
    void marcarTodasZeraAContagem() {
        notificar(logado, "a", LocalDateTime.now(), null);
        notificar(logado, "b", LocalDateTime.now(), null);
        notificar(outro, "c", LocalDateTime.now(), null);
        assertEquals(2, service.contarNaoLidas());

        int marcadas = service.marcarTodasComoLidas();

        assertEquals(2, marcadas);
        assertEquals(0, service.contarNaoLidas());
        assertEquals(1, notificacaoRepository.countByDestinatarioPublicIdAndLidaEmIsNull(outro.getPublicId()));
    }

    @Test
    void sizeAcimaDe100EhLimitado() {
        for (int i = 0; i < 105; i++) {
            notificar(logado, "n" + i, LocalDateTime.of(2026, 1, 1, 0, 0).plusMinutes(i), null);
        }

        assertEquals(100, service.listar(false, 0, 500).size());
    }
}
