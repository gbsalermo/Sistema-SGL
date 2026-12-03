package com.sgl.dto.request;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Pedido de reserva: horário local de São Paulo, sem fuso (ex.: "2026-12-03T11:30:00"). */
@Data
@Schema(description = "Dados para reservar um equipamento.")
public class ReservaRequestDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "Início (começo de um bloco de 30 min).", example = "2026-12-03T11:30:00")
    @NotNull(message = "inicio é obrigatório")
    private LocalDateTime inicio;

    @Schema(description = "Fim (final de um bloco do mesmo dia; pode atravessar o almoço).", example = "2026-12-03T15:00:00")
    @NotNull(message = "fim é obrigatório")
    private LocalDateTime fim;

    @Size(max = 255, message = "observacao deve ter no máximo 255 caracteres")
    private String observacao;
}
