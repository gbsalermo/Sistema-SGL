package com.sgl.dto.request;

import java.io.Serializable;
import java.time.LocalDate;

import com.sgl.model.enums.TipoManutencao;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "Dados para agendar uma manutenção avulsa (sem plano periódico).")
@Data
public class AgendamentoManutencaoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Tipo da manutenção agendada.", example = "PREVENTIVA")
    @NotNull(message = "tipo é obrigatório")
    private TipoManutencao tipo;

    @Schema(description = "Data prevista (hoje ou futura).", example = "2027-03-01")
    @NotNull(message = "dataPrevista é obrigatória")
    @FutureOrPresent(message = "dataPrevista não pode ser passada")
    private LocalDate dataPrevista;

    @Schema(description = "Observação sobre o que será feito (opcional).")
    private String descricaoProblema;
}
