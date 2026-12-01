package com.sgl.service.alertas;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.model.AlertaManutencaoEnviado;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Notificacao;
import com.sgl.model.Usuario;
import com.sgl.model.enums.TipoReferenciaNotificacao;
import com.sgl.repository.AlertaManutencaoEnviadoRepository;
import com.sgl.repository.NotificacaoRepository;

import lombok.RequiredArgsConstructor;

/**
 * Persists the alerts of one maintenance in its own transaction, separate from the routine's.
 * The milestone rows and the notifications commit or roll back together, so an alert is never
 * marked as sent without its notifications, and one failing maintenance never affects the others.
 */
@Component
@RequiredArgsConstructor
public class RegistroAlertaManutencao {

    /** Notification to create: the most severe item of this maintenance for one person. */
    public record Aviso(Usuario destinatario, ItemAlerta item) {
    }

    private final AlertaManutencaoEnviadoRepository alertaRepository;
    private final NotificacaoRepository notificacaoRepository;

    /**
     * Records the new milestones of one maintenance and creates its notifications, atomically.
     * Throws (and rolls everything back) on any DB failure, including a unique-key collision when
     * a concurrent run recorded the same milestone first; the caller then skips this maintenance.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void gravar(ManutencaoEquipamento manutencao, List<MarcoAlerta> marcos, List<Aviso> avisos) {
        alertaRepository.saveAll(marcos.stream().map(marco -> AlertaManutencaoEnviado.builder()
                .manutencao(manutencao).tipoAlerta(marco.chave())
                .dataPrevista(manutencao.getDataPrevista()).build()).toList());
        notificacaoRepository.saveAll(avisos.stream().map(aviso -> Notificacao.builder()
                .destinatario(aviso.destinatario())
                .titulo(TextoAlertaManutencao.titulo(aviso.item()))
                .mensagem(TextoAlertaManutencao.mensagem(aviso.item()))
                .referenciaTipo(TipoReferenciaNotificacao.EQUIPAMENTO)
                .referenciaId(aviso.item().equipamentoId()).build()).toList());
        // Flush inside this transaction so constraint violations surface here, not at commit time.
        alertaRepository.flush();
    }

    /**
     * Records a single milestone without notifying. Returns false when it was already recorded.
     * Used to seed state (e.g. alerts sent before) and by tests.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean registrar(ManutencaoEquipamento manutencao, MarcoAlerta marco) {
        if (alertaRepository.existsByManutencaoIdAndTipoAlertaAndDataPrevista(manutencao.getId(), marco.chave(),
                manutencao.getDataPrevista())) {
            return false;
        }
        alertaRepository.saveAndFlush(AlertaManutencaoEnviado.builder().manutencao(manutencao)
                .tipoAlerta(marco.chave()).dataPrevista(manutencao.getDataPrevista()).build());
        return true;
    }
}
