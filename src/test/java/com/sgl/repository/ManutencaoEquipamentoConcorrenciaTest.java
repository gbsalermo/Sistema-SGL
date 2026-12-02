package com.sgl.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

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
 * Two people acting on the same maintenance at almost the same time (e.g. one concludes while
 * the other cancels) must not both win silently: the second write is rejected.
 *
 * Deliberately NOT @Transactional: each repository call runs in its own transaction, so the two
 * copies loaded below are detached snapshots, exactly like two concurrent HTTP requests.
 * Because nothing is rolled back automatically, the created rows are removed in @AfterEach.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
class ManutencaoEquipamentoConcorrenciaTest {

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private ManutencaoEquipamentoRepository manutencaoRepository;

    private Unidade unidade;
    private Laboratorio laboratorio;
    private Usuario usuario;
    private Equipamento equipamento;
    private ManutencaoEquipamento manutencao;

    @AfterEach
    void removerDados() {
        if (manutencao != null) manutencaoRepository.deleteById(manutencao.getId());
        if (equipamento != null) equipamentoRepository.deleteById(equipamento.getId());
        if (usuario != null) usuarioRepository.deleteById(usuario.getId());
        if (laboratorio != null) laboratorioRepository.deleteById(laboratorio.getId());
        if (unidade != null) unidadeRepository.deleteById(unidade.getId());
    }

    @Test
    void segundaGravacaoComCopiaDesatualizadaEhRejeitada() {
        unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Concorrência")
                .sigla("UC-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(910101).build());
        laboratorio = laboratorioRepository.saveAndFlush(
                Laboratorio.builder().unidade(unidade).nome("Lab Concorrência").ativo(true).build());
        equipamento = equipamentoRepository.saveAndFlush(
                Equipamento.builder().laboratorio(laboratorio).nome("Estufa").build());
        Usuario u = new Usuario();
        u.setNome("Registrador");
        u.setPerfil(Perfil.GESTOR);
        u.setUnidade(unidade);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        usuario = usuarioRepository.saveAndFlush(u);
        manutencao = manutencaoRepository.saveAndFlush(ManutencaoEquipamento.builder()
                .equipamento(equipamento).laboratorio(laboratorio).registradoPor(usuario)
                .tipo(TipoManutencao.PREVENTIVA).status(StatusManutencao.ABERTA)
                .dataAbertura(LocalDate.now()).build());

        // Both "requests" read the same version before either one writes.
        ManutencaoEquipamento quemCancela = manutencaoRepository.findById(manutencao.getId()).orElseThrow();
        ManutencaoEquipamento quemConclui = manutencaoRepository.findById(manutencao.getId()).orElseThrow();

        quemCancela.setStatus(StatusManutencao.CANCELADA);
        quemCancela.setMotivoCancelamento("Equipamento será substituído");
        manutencaoRepository.saveAndFlush(quemCancela);

        quemConclui.setStatus(StatusManutencao.CONCLUIDA);
        quemConclui.setDataConclusao(LocalDate.now());
        quemConclui.setServicoRealizado("Limpeza");
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> manutencaoRepository.saveAndFlush(quemConclui));

        // The first write is the one that stays.
        assertEquals(StatusManutencao.CANCELADA,
                manutencaoRepository.findById(manutencao.getId()).orElseThrow().getStatus());
    }
}
