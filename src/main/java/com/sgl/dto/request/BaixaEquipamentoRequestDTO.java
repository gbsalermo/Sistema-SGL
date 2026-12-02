package com.sgl.dto.request;

import java.io.Serializable;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import lombok.Data;

@Schema(description = "Dados para dar baixa (desativar) um equipamento.")
@Data
public class BaixaEquipamentoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Data da baixa (hoje ou passada).", example = "2026-11-30")
    @NotNull(message = "dataBaixa é obrigatória")
    @PastOrPresent(message = "dataBaixa não pode ser futura")
    private LocalDate dataBaixa;

    @Schema(description = "Motivo da baixa.", example = "Equipamento danificado sem conserto")
    @NotBlank(message = "motivo é obrigatório")
    private String motivo;
}
