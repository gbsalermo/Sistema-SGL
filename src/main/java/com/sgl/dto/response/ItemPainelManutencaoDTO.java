package com.sgl.dto.response;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "Uma manutenção pendente (agendada ou aberta) exibida no painel.")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ItemPainelManutencaoDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID manutencaoId;
    private UUID equipamentoId;
    private String equipamentoNome;
    private UUID laboratorioId;
    private String laboratorioNome;
    private TipoManutencao tipo;
    private StatusManutencao status;
    private LocalDate dataPrevista;

    @Schema(description = "Dias entre hoje e a data prevista; negativo significa atraso.")
    private long dias;
}
