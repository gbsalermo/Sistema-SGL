package com.sgl.dto.request;

import java.io.Serializable;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "Dados para cadastrar ou editar um equipamento de laboratório.")
@Data
public class EquipamentoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "UUID público do laboratório dono do equipamento.")
    @NotNull(message = "laboratorioId é obrigatório")
    private UUID laboratorioId;

    @Schema(description = "Nome do equipamento.", example = "Balança analítica")
    @NotBlank(message = "nome é obrigatório")
    @Size(max = 150, message = "nome deve ter no máximo 150 caracteres")
    private String nome;

    @Size(max = 100, message = "marca deve ter no máximo 100 caracteres")
    private String marca;

    @Size(max = 100, message = "modelo deve ter no máximo 100 caracteres")
    private String modelo;

    @Size(max = 100, message = "numeroSerie deve ter no máximo 100 caracteres")
    private String numeroSerie;

    @Schema(description = "Ano de fabricação (não pode ser futuro).", example = "2020")
    @Min(value = 1900, message = "anoFabricacao deve ser maior ou igual a 1900")
    private Short anoFabricacao;

    @Schema(description = "Número de patrimônio, único na unidade.", example = "PT-001")
    @Size(max = 50, message = "patrimonio deve ter no máximo 50 caracteres")
    private String patrimonio;

    private String observacao;

    // Disponível para reserva por qualquer pessoa da unidade. Nulo = não mexe (mantém o valor atual).
    private Boolean reservavel;
}
