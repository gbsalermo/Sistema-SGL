package com.sgl.dto.request;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

import com.sgl.model.enums.ExecutorManutencao;
import com.sgl.model.enums.TipoManutencao;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "Dados para registrar ou editar uma manutenção de equipamento.")
@Data
public class ManutencaoEquipamentoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Tipo da manutenção.", example = "CORRETIVA")
    @NotNull(message = "tipo é obrigatório")
    private TipoManutencao tipo;

    @Schema(description = "Data em que a manutenção começou (hoje ou passada).", example = "2026-11-30")
    @NotNull(message = "dataAbertura é obrigatória")
    @PastOrPresent(message = "dataAbertura não pode ser futura")
    private LocalDate dataAbertura;

    @Schema(description = "Preenchida = registro retroativo, já concluído (exige servicoRealizado).", example = "2026-12-01")
    @PastOrPresent(message = "dataConclusao não pode ser futura")
    private LocalDate dataConclusao;

    @Schema(description = "Se o equipamento fica indisponível enquanto a manutenção estiver aberta.")
    private boolean equipamentoParado;

    @Schema(description = "Descrição do problema.")
    private String descricaoProblema;

    @Schema(description = "Serviço realizado (obrigatório quando já vier concluída).")
    private String servicoRealizado;

    @Schema(description = "Quem executou: INTERNO ou EXTERNO.")
    private ExecutorManutencao executorTipo;

    @Size(max = 150, message = "empresaExecutora deve ter no máximo 150 caracteres")
    private String empresaExecutora;

    @Size(max = 150, message = "tecnico deve ter no máximo 150 caracteres")
    private String tecnico;

    @Size(max = 50, message = "numeroOsNf deve ter no máximo 50 caracteres")
    private String numeroOsNf;

    @Schema(description = "Custo total em reais.", example = "350.00")
    @DecimalMin(value = "0.00", message = "custo não pode ser negativo")
    @Digits(integer = 10, fraction = 2, message = "custo deve ter até 10 dígitos inteiros e 2 decimais")
    private BigDecimal custo;
}
