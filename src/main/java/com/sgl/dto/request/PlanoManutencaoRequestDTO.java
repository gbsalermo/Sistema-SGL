package com.sgl.dto.request;

import java.io.Serializable;
import java.time.LocalDate;

import com.sgl.model.enums.TipoManutencao;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "Dados para criar ou editar um plano de manutenção periódica.")
@Data
public class PlanoManutencaoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Tipo da manutenção do plano (corretiva não é aceita). Não muda depois de criado.", example = "CALIBRACAO")
    @NotNull(message = "tipo é obrigatório")
    private TipoManutencao tipo;

    @Schema(description = "De quantos em quantos meses a manutenção se repete.", example = "12")
    @NotNull(message = "periodicidadeMeses é obrigatória")
    @Min(value = 1, message = "periodicidadeMeses deve ser no mínimo 1")
    @Max(value = 120, message = "periodicidadeMeses deve ser no máximo 120")
    private Short periodicidadeMeses;

    @Schema(description = "Quantos dias antes do vencimento o item passa a ser 'próxima'. Vazio = 30.", example = "30")
    @Min(value = 1, message = "antecedenciaAvisoDias deve ser no mínimo 1")
    @Max(value = 365, message = "antecedenciaAvisoDias deve ser no máximo 365")
    private Short antecedenciaAvisoDias;

    @Schema(description = "Descrição livre do plano.", example = "Calibração anual com a RBC")
    @Size(max = 255, message = "descricao deve ter no máximo 255 caracteres")
    private String descricao;

    @Schema(description = "Data prevista da primeira manutenção. Obrigatória só na criação.", example = "2026-12-15")
    @FutureOrPresent(message = "primeiraDataPrevista não pode estar no passado")
    private LocalDate primeiraDataPrevista;
}
