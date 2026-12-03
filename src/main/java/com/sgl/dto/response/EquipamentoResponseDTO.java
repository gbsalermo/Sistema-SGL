package com.sgl.dto.response;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

import com.sgl.model.Equipamento;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;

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

    @Schema(description = "Menor data prevista entre as manutenções agendadas/abertas; nula se não houver.")
    private LocalDate proximaDataPrevista;

    @Schema(description = "Pior situação de prazo entre as manutenções agendadas/abertas; nula se não houver.")
    private SituacaoPrazo situacaoPrazo;

    /** Converte a entidade; só expõe publicIds, nunca o id numérico. */
    // Aparece na tela de reserva de equipamentos.
    private boolean reservavel;

    public EquipamentoResponseDTO(Equipamento e) {
        this.id = e.getPublicId();
        this.reservavel = e.isReservavel();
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
