package com.sgl.service.alertas;

import java.time.LocalDate;
import java.util.UUID;

import com.sgl.model.enums.TipoAlertaManutencao;
import com.sgl.model.enums.TipoManutencao;

/**
 * One maintenance line of an alert summary. {@code dias} is dataPrevista − hoje (negative when
 * late); {@code marco} is the milestone alerted today, or null for "ainda pendentes" items.
 */
public record ItemAlerta(UUID manutencaoId, UUID equipamentoId, String equipamentoNome, String laboratorioNome,
        TipoManutencao tipo, LocalDate dataPrevista, long dias, TipoAlertaManutencao marco) {

    ItemAlerta comMarco(TipoAlertaManutencao novoMarco) {
        return new ItemAlerta(manutencaoId, equipamentoId, equipamentoNome, laboratorioNome, tipo, dataPrevista,
                dias, novoMarco);
    }
}
