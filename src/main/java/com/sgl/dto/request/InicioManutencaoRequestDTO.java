package com.sgl.dto.request;

import java.io.Serializable;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import lombok.Data;

@Schema(description = "Dados para iniciar uma manutenção agendada (ela passa a ABERTA).")
@Data
public class InicioManutencaoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Data em que a manutenção começou (hoje ou passada).", example = "2026-11-30")
    @NotNull(message = "dataAbertura é obrigatória")
    @PastOrPresent(message = "dataAbertura não pode ser futura")
    private LocalDate dataAbertura;

    @Schema(description = "O equipamento fica parado durante a manutenção?")
    private boolean equipamentoParado;

    @Schema(description = "Descrição do problema ou do serviço (opcional).")
    private String descricaoProblema;
}
