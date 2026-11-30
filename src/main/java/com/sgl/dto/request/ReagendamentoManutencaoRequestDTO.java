package com.sgl.dto.request;

import java.io.Serializable;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "Nova data prevista de uma manutenção agendada.")
@Data
public class ReagendamentoManutencaoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Nova data prevista (hoje ou futura).", example = "2027-01-15")
    @NotNull(message = "dataPrevista é obrigatória")
    @FutureOrPresent(message = "dataPrevista não pode ser passada")
    private LocalDate dataPrevista;
}
