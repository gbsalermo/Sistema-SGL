package com.sgl.dto.request;

import java.io.Serializable;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "Dados para reativar um plano suspenso.")
@Data
public class ReativacaoPlanoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Data prevista da nova manutenção agendada.", example = "2026-12-15")
    @NotNull(message = "proximaDataPrevista é obrigatória")
    @FutureOrPresent(message = "proximaDataPrevista não pode estar no passado")
    private LocalDate proximaDataPrevista;
}
