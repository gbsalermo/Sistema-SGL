package com.sgl.dto.response;

import java.time.LocalDate;

/** Manutenção prevista (ou aberta sem parar o equipamento) num dia: só aviso, não bloqueia. */
public record AvisoManutencaoDTO(LocalDate data, String descricao) {
}
