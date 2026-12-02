package com.sgl.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    // Código corporativo da unidade é único: cada chamada recebe o seu, de forma fixa.
    private Equipamento novoEquipamento(int codigoUnidade) {
        Unidade unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Repo")
                .sigla("UR-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(codigoUnidade).build());
        Laboratorio lab = laboratorioRepository.saveAndFlush(
                Laboratorio.builder().unidade(unidade).nome("Lab Repo").ativo(true).build());
        return equipamentoRepository.saveAndFlush(
                Equipamento.builder().laboratorio(lab).nome("Balança").build());
    }

    private Usuario novoUsuario(Equipamento e) {
        Usuario u = new Usuario();
        u.setNome("Registrador");
        // Perfil (legado) ainda é exigido pelo Usuario nos fixtures de teste.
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
        Equipamento e = novoEquipamento(910001);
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
        Equipamento a = novoEquipamento(910002);
        Equipamento b = novoEquipamento(910003);
        manutencao(a, novoUsuario(a), StatusManutencao.ABERTA, true);

        assertFalse(manutencaoRepository.existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(
                b.getId(), StatusManutencao.ABERTA));
    }

    // Relatório: a manutenção de outra unidade nunca aparece; laboratorioId nulo = unidade inteira.
    @Test
    void findParaRelatorioFiltraUnidadeELaboratorio() {
        Equipamento daUnidade = novoEquipamento(910004);
        Equipamento deOutra = novoEquipamento(910005);
        manutencao(daUnidade, novoUsuario(daUnidade), StatusManutencao.CONCLUIDA, false);
        manutencao(deOutra, novoUsuario(deOutra), StatusManutencao.CONCLUIDA, false);
        var unidadeId = daUnidade.getLaboratorio().getUnidade().getPublicId();

        assertEquals(1, manutencaoRepository.findParaRelatorio(unidadeId, null).size());
        assertEquals(1, manutencaoRepository.findParaRelatorio(unidadeId,
                daUnidade.getLaboratorio().getPublicId()).size());
        assertEquals(0, manutencaoRepository.findParaRelatorio(unidadeId,
                deOutra.getLaboratorio().getPublicId()).size());
    }
}
