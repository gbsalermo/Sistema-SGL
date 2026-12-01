package com.sgl.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.model.Notificacao;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoUsuario;

@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
@Transactional
class NotificacaoRepositoryTest {

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private NotificacaoRepository notificacaoRepository;

    private Unidade unidade;

    private Usuario novoUsuario(int codigoUnidade) {
        if (unidade == null) {
            unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Notif")
                    .sigla("UN-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(codigoUnidade).build());
        }
        Usuario u = new Usuario();
        u.setNome("Destinatário");
        u.setPerfil(Perfil.GESTOR);
        u.setUnidade(unidade);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        return usuarioRepository.saveAndFlush(u);
    }

    private Notificacao notificar(Usuario destinatario, LocalDateTime lidaEm) {
        return notificacaoRepository.saveAndFlush(Notificacao.builder()
                .destinatario(destinatario).titulo("Manutenção atrasada").mensagem("Balança")
                .lidaEm(lidaEm).build());
    }

    @Test
    void criadaEmUsaOHorarioDeSaoPauloIndependenteDoFusoDaJvm() {
        Usuario a = novoUsuario(930001);
        java.util.TimeZone original = java.util.TimeZone.getDefault();
        // The app stores São Paulo wall-clock time; it must not depend on the JVM default zone.
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
        try {
            Notificacao n = notificar(a, null);

            long diferenca = java.time.Duration.between(n.getCriadaEm(),
                    LocalDateTime.now(java.time.ZoneId.of("America/Sao_Paulo"))).abs().toMinutes();
            org.junit.jupiter.api.Assertions.assertTrue(diferenca < 2, "criadaEm deve estar em America/Sao_Paulo");
        } finally {
            java.util.TimeZone.setDefault(original);
        }
    }

    @Test
    void contaSoNaoLidasDoProprioDestinatario() {
        Usuario a = novoUsuario(930001);
        Usuario b = novoUsuario(930001);
        notificar(a, null);
        notificar(a, null);
        notificar(a, LocalDateTime.now());
        notificar(b, null);

        assertEquals(2, notificacaoRepository.countByDestinatarioPublicIdAndLidaEmIsNull(a.getPublicId()));
        assertEquals(3, notificacaoRepository
                .findByDestinatarioPublicIdOrderByCriadaEmDesc(a.getPublicId(), PageRequest.of(0, 10)).size());
        assertEquals(2, notificacaoRepository
                .findByDestinatarioPublicIdAndLidaEmIsNullOrderByCriadaEmDesc(a.getPublicId(), PageRequest.of(0, 10))
                .size());
    }

    @Test
    void marcarTodasSoAfetaODestinatario() {
        Usuario a = novoUsuario(930002);
        Usuario b = novoUsuario(930002);
        notificar(a, null);
        notificar(a, null);
        notificar(b, null);

        int afetadas = notificacaoRepository.marcarTodasComoLidas(a.getPublicId(), LocalDateTime.now());

        assertEquals(2, afetadas);
        assertEquals(0, notificacaoRepository.countByDestinatarioPublicIdAndLidaEmIsNull(a.getPublicId()));
        assertEquals(1, notificacaoRepository.countByDestinatarioPublicIdAndLidaEmIsNull(b.getPublicId()));
    }
}
