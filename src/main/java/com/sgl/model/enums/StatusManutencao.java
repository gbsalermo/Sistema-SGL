package com.sgl.model.enums;

/** Ciclo de vida de uma manutenção: AGENDADA -> ABERTA -> CONCLUIDA, ou CANCELADA. AGENDADA já existe para não exigir migration depois (uso a partir da fase 2). */
public enum StatusManutencao {
    AGENDADA, ABERTA, CONCLUIDA, CANCELADA
}
