package com.sgl.service.alertas;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.model.AlertaManutencaoEnviado;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.repository.AlertaManutencaoEnviadoRepository;

import lombok.RequiredArgsConstructor;

/**
 * Records that a milestone was alerted. A separate bean with its own transaction so that a
 * unique-key collision (another run recorded the same alert first) only rolls back this insert,
 * never the whole routine. The caller treats a DataIntegrityViolationException as "already sent".
 */
@Component
@RequiredArgsConstructor
public class RegistroAlertaManutencao {

    private final AlertaManutencaoEnviadoRepository repository;

    /** Returns true only when this call recorded the alert, i.e. the caller should notify. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean registrar(ManutencaoEquipamento manutencao, MarcoAlerta marco) {
        String chave = marco.chave();
        if (repository.existsByManutencaoIdAndTipoAlertaAndDataPrevista(manutencao.getId(), chave,
                manutencao.getDataPrevista())) {
            return false;
        }
        // Flush now so a concurrent duplicate fails here, inside this transaction.
        repository.saveAndFlush(AlertaManutencaoEnviado.builder().manutencao(manutencao).tipoAlerta(chave)
                .dataPrevista(manutencao.getDataPrevista()).build());
        return true;
    }
}
