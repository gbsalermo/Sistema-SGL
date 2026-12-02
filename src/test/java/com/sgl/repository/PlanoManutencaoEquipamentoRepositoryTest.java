package com.sgl.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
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

/** Prova, com H2, que a consulta da agenda respeita status, data prevista e unidade/laboratório. */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
@Transactional
class PlanoManutencaoEquipamentoRepositoryTest {

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private ManutencaoEquipamentoRepository manutencaoRepository;

    private Laboratorio novoLab(int codigoUnidade) {
        Unidade unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Agenda")
                .sigla("UA-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(codigoUnidade).build());
        return laboratorioRepository.saveAndFlush(
                Laboratorio.builder().unidade(unidade).nome("Lab Agenda").ativo(true).build());
    }

    private Usuario novoUsuario(Laboratorio lab) {
        Usuario u = new Usuario();
        u.setNome("Registrador");
        // Perfil (legado) ainda é exigido pelo Usuario nos fixtures de teste.
        u.setPerfil(Perfil.GESTOR);
        u.setUnidade(lab.getUnidade());
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        return usuarioRepository.saveAndFlush(u);
    }

    private ManutencaoEquipamento manutencao(Laboratorio lab, Usuario u, StatusManutencao status, LocalDate prevista) {
        Equipamento e = equipamentoRepository.saveAndFlush(
                Equipamento.builder().laboratorio(lab).nome("Balança").build());
        return manutencaoRepository.saveAndFlush(ManutencaoEquipamento.builder()
                .equipamento(e).laboratorio(lab).registradoPor(u)
                .tipo(TipoManutencao.PREVENTIVA).status(status).dataPrevista(prevista).build());
    }

    @Test
    void agendaPendenteFiltraPorStatusDataEUnidade() {
        Laboratorio labA = novoLab(920001);
        Laboratorio labB = novoLab(920002);
        Usuario u = novoUsuario(labA);
        Usuario uB = novoUsuario(labB);

        ManutencaoEquipamento agendadaA = manutencao(labA, u, StatusManutencao.AGENDADA, LocalDate.now().plusDays(5));
        manutencao(labA, u, StatusManutencao.ABERTA, null);
        manutencao(labA, u, StatusManutencao.CONCLUIDA, LocalDate.now().minusDays(5));
        manutencao(labB, uB, StatusManutencao.AGENDADA, LocalDate.now().plusDays(5));

        List<StatusManutencao> status = List.of(StatusManutencao.AGENDADA, StatusManutencao.ABERTA);

        List<ManutencaoEquipamento> daUnidadeA = manutencaoRepository.findAgendaPendente(
                labA.getUnidade().getPublicId(), null, status);
        assertEquals(1, daUnidadeA.size());
        assertEquals(agendadaA.getId(), daUnidadeA.get(0).getId());

        // Laboratório B pertence a outra unidade: nada a mostrar.
        assertTrue(manutencaoRepository.findAgendaPendente(
                labA.getUnidade().getPublicId(), labB.getPublicId(), status).isEmpty());
    }
}
