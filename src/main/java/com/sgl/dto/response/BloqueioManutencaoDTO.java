package com.sgl.dto.response;

import java.time.LocalDate;

/** Dias sem reserva porque o equipamento está parado em manutenção; {@code ate} nulo = até concluir. */
public record BloqueioManutencaoDTO(LocalDate de, LocalDate ate) {
}
