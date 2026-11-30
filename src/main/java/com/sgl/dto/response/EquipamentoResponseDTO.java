package com.sgl.dto.response;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

import com.sgl.model.Equipamento;
import com.sgl.model.enums.SituacaoEquipamento;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "Equipamento de laboratório retornado pela API.")
@Data
@NoArgsConstructor
public class EquipamentoResponseDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID id;
    private UUID laboratorioId;
    private String laboratorioNome;
    private String nome;
    private String marca;
    private String modelo;
    private Short anoFabricacao;
    private String numeroSerie;
    private String patrimonio;
    private SituacaoEquipamento situacao;
    private String observacao;
    private LocalDate dataBaixa;
    private String motivoBaixa;

    /** Converte a entidade; só expõe publicIds, nunca o id numérico. */
    public EquipamentoResponseDTO(Equipamento e) {
        this.id = e.getPublicId();
        this.laboratorioId = e.getLaboratorio().getPublicId();
        this.laboratorioNome = e.getLaboratorio().getNome();
        this.nome = e.getNome();
        this.marca = e.getMarca();
        this.modelo = e.getModelo();
        this.anoFabricacao = e.getAnoFabricacao();
        this.numeroSerie = e.getNumeroSerie();
        this.patrimonio = e.getPatrimonio();
        this.situacao = e.getSituacao();
        this.observacao = e.getObservacao();
        this.dataBaixa = e.getDataBaixa();
        this.motivoBaixa = e.getMotivoBaixa();
    }
}
