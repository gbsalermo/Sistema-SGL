package com.sgl.service.alertas;

import com.sgl.model.enums.TipoAlertaManutencao;

/**
 * A milestone reached by a maintenance. {@code semana} only matters for ATRASO
 * (completed weeks of delay); it is 0 for the other types.
 */
public record MarcoAlerta(TipoAlertaManutencao tipo, int semana) {

    /** Idempotency key: ATRASO is sent once per week of delay, other types once overall. */
    public String chave() {
        return tipo == TipoAlertaManutencao.ATRASO ? "ATRASO_SEMANA_" + semana : tipo.name();
    }
}
