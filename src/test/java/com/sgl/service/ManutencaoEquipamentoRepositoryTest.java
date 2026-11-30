package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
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
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.UnidadeRepository;
import com.sgl.repository.UsuarioRepository;

/**
 * Prova, com banco real (H2), que a consulta que decide a situação do equipamento só conta
 * manutenções ABERTAS que o deixam PARADO. É a base da regra "duas abertas, conclui uma,
 * continua em manutenção". @Transactional: tudo é desfeito ao fim de cada teste.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
@Transactional
class ManutencaoEquipamentoRepositoryTest {

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private ManutencaoEquipamentoRepository manutencaoRepository;

    private Equipamento novoEquipamento() {
        Unidade unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Repo")
                .sigla("UR-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(900000 + (int) (Math.random() * 90000)).build());
        Laboratorio lab = laboratorioRepository.saveAndFlush(
                Laboratorio.builder().unidade(unidade).nome("Lab Repo").ativo(true).build());
        return equipamentoRepository.saveAndFlush(
                Equipamento.builder().laboratorio(lab).nome("Balança").build());
    }

    private Usuario novoUsuario(Equipamento e) {
        Usuario u = new Usuario();
        u.setNome("Registrador");
        u.setPerfil(Perfil.GESTOR);
        u.setUnidade(e.getLaboratorio().getUnidade());
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        return usuarioRepository.saveAndFlush(u);
    }

    private void manutencao(Equipamento e, Usuario u, StatusManutencao status, boolean parado) {
        manutencaoRepository.saveAndFlush(ManutencaoEquipamento.builder()
                .equipamento(e).laboratorio(e.getLaboratorio()).registradoPor(u)
                .tipo(TipoManutencao.CORRETIVA).status(status).equipamentoParado(parado)
                .dataAbertura(LocalDate.now().minusDays(1)).build());
    }

    @Test
    void contaSomenteAbertaEParada() {
        Equipamento e = novoEquipamento();
        Usuario u = novoUsuario(e);

        // Nenhuma manutenção que o deixe parado e aberto: nada a contar.
        manutencao(e, u, StatusManutencao.ABERTA, false);
        manutencao(e, u, StatusManutencao.CONCLUIDA, true);
        manutencao(e, u, StatusManutencao.CANCELADA, true);
        manutencao(e, u, StatusManutencao.AGENDADA, true);
        assertFalse(manutencaoRepository.existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(
                e.getId(), StatusManutencao.ABERTA));

        // Basta UMA aberta e parada para contar.
        manutencao(e, u, StatusManutencao.ABERTA, true);
        assertTrue(manutencaoRepository.existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(
                e.getId(), StatusManutencao.ABERTA));
    }

    @Test
    void naoContaManutencaoDeOutroEquipamento() {
        Equipamento a = novoEquipamento();
        Equipamento b = novoEquipamento();
        manutencao(a, novoUsuario(a), StatusManutencao.ABERTA, true);

        assertFalse(manutencaoRepository.existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(
                b.getId(), StatusManutencao.ABERTA));
    }
}
