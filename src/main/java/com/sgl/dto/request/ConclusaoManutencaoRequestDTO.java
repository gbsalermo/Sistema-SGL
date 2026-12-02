package com.sgl.dto.request;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

import com.sgl.model.enums.ExecutorManutencao;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "Dados para concluir uma manutenção aberta.")
@Data
public class ConclusaoManutencaoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Data da conclusão (hoje ou passada, não anterior à abertura).", example = "2026-12-01")
    @NotNull(message = "dataConclusao é obrigatória")
    @PastOrPresent(message = "dataConclusao não pode ser futura")
    private LocalDate dataConclusao;

    @Schema(description = "Data em que a manutenção começou. Só vale ao concluir uma AGENDADA; se omitida, usa a dataConclusao.")
    @PastOrPresent(message = "dataAbertura não pode ser futura")
    private LocalDate dataAbertura;

    @Schema(description = "O que foi feito.")
    @NotBlank(message = "servicoRealizado é obrigatório")
    private String servicoRealizado;

    @Schema(description = "Quem executou (opcional; se omitido, mantém o já registrado).")
    private ExecutorManutencao executorTipo;

    @Size(max = 150, message = "empresaExecutora deve ter no máximo 150 caracteres")
    private String empresaExecutora;

    @Size(max = 150, message = "tecnico deve ter no máximo 150 caracteres")
    private String tecnico;

    @Size(max = 50, message = "numeroOsNf deve ter no máximo 50 caracteres")
    private String numeroOsNf;

    @DecimalMin(value = "0.00", message = "custo não pode ser negativo")
    @Digits(integer = 10, fraction = 2, message = "custo deve ter até 10 dígitos inteiros e 2 decimais")
    private BigDecimal custo;
}
