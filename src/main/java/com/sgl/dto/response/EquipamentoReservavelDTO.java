package com.sgl.dto.response;

import java.util.UUID;

/** Equipamento que aparece no seletor da tela de reserva (sem dados da ficha). */
public record EquipamentoReservavelDTO(UUID id, String nome, String patrimonio, UUID laboratorioId, String laboratorioNome) {
}
