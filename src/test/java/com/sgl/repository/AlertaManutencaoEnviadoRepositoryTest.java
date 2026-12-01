package com.sgl.repository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.model.AlertaManutencaoEnviado;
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
 * Proves the unique key (maintenance, alert type, planned date) is enforced by the database:
 * it is what keeps the daily job idempotent even if two runs overlap.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
@Transactional
class AlertaManutencaoEnviadoRepositoryTest {

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private ManutencaoEquipamentoRepository manutencaoRepository;
    @Autowired private AlertaManutencaoEnviadoRepository alertaRepository;

    private ManutencaoEquipamento novaManutencao(int codigoUnidade) {
        Unidade unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Alerta")
                .sigla("UA-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(codigoUnidade).build());
        Laboratorio lab = laboratorioRepository.saveAndFlush(
                Laboratorio.builder().unidade(unidade).nome("Lab Alerta").ativo(true).build());
        Equipamento equipamento = equipamentoRepository.saveAndFlush(
                Equipamento.builder().laboratorio(lab).nome("Balança").build());
        Usuario u = new Usuario();
        u.setNome("Registrador");
        u.setPerfil(Perfil.GESTOR);
        u.setUnidade(unidade);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        u = usuarioRepository.saveAndFlush(u);
        return manutencaoRepository.saveAndFlush(ManutencaoEquipamento.builder()
                .equipamento(equipamento).laboratorio(lab).registradoPor(u)
                .tipo(TipoManutencao.PREVENTIVA).status(StatusManutencao.AGENDADA)
                .dataPrevista(LocalDate.now().minusDays(3)).build());
    }

    private AlertaManutencaoEnviado alerta(ManutencaoEquipamento m, String tipo, LocalDate data) {
        return AlertaManutencaoEnviado.builder().manutencao(m).tipoAlerta(tipo).dataPrevista(data).build();
    }

    @Test
    void chaveUnicaImpedeAlertaDuplicado() {
        ManutencaoEquipamento m = novaManutencao(920001);
        LocalDate data = LocalDate.now().minusDays(3);
        alertaRepository.saveAndFlush(alerta(m, "ATRASO_SEMANA_2", data));

        assertTrue(alertaRepository.existsByManutencaoIdAndTipoAlertaAndDataPrevista(
                m.getId(), "ATRASO_SEMANA_2", data));
        assertThrows(DataIntegrityViolationException.class,
                () -> alertaRepository.saveAndFlush(alerta(m, "ATRASO_SEMANA_2", data)));
    }

    @Test
    void mesmoTipoComOutraDataPrevistaEhPermitido() {
        ManutencaoEquipamento m = novaManutencao(920002);
        LocalDate data = LocalDate.now().minusDays(3);
        alertaRepository.saveAndFlush(alerta(m, "ATRASO_SEMANA_2", data));
        alertaRepository.saveAndFlush(alerta(m, "ATRASO_SEMANA_2", data.plusDays(30)));

        assertFalse(alertaRepository.existsByManutencaoIdAndTipoAlertaAndDataPrevista(
                m.getId(), "ATRASO_SEMANA_2", data.plusDays(1)));
        assertTrue(alertaRepository.existsByManutencaoIdAndTipoAlertaAndDataPrevista(
                m.getId(), "ATRASO_SEMANA_2", data.plusDays(30)));
    }
}
