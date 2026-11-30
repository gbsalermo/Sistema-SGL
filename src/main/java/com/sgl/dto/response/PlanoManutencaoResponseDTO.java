package com.sgl.dto.response;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

import com.sgl.model.PlanoManutencaoEquipamento;
import com.sgl.model.enums.TipoManutencao;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "Plano de manutenção periódica retornado pela API.")
@Data
@NoArgsConstructor
public class PlanoManutencaoResponseDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID id;
    private UUID equipamentoId;
    private TipoManutencao tipo;
    private Short periodicidadeMeses;
    private Short antecedenciaAvisoDias;
    private String descricao;
    private boolean ativo;

    @Schema(description = "Data prevista da manutenção AGENDADA do plano; nulo se não houver.")
    private LocalDate proximaDataPrevista;

    /** Converte a entidade; só expõe publicIds, nunca o id numérico. */
    public PlanoManutencaoResponseDTO(PlanoManutencaoEquipamento p, LocalDate proximaDataPrevista) {
        this.id = p.getPublicId();
        this.equipamentoId = p.getEquipamento().getPublicId();
        this.tipo = p.getTipo();
        this.periodicidadeMeses = p.getPeriodicidadeMeses();
        this.antecedenciaAvisoDias = p.getAntecedenciaAvisoDias();
        this.descricao = p.getDescricao();
        this.ativo = p.isAtivo();
        this.proximaDataPrevista = proximaDataPrevista;
    }
}
