package com.sgl.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.sgl.model.enums.SituacaoEquipamento;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Equipamento de um laboratório. A unidade (tenant) é obtida pelo laboratório.
 * Para o mundo externo (API) usamos sempre o publicId, nunca o id numérico.
 */
@Entity
@Table(name = "equipamentos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Equipamento implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "laboratorio_id", nullable = false)
    private Laboratorio laboratorio;

    @Column(nullable = false, length = 150)
    private String nome;

    @Column(length = 100)
    private String marca;

    @Column(length = 100)
    private String modelo;

    @Column(name = "ano_fabricacao")
    private Short anoFabricacao;

    @Column(name = "numero_serie", length = 100)
    private String numeroSerie;

    @Column(length = 50)
    private String patrimonio;

    // @Builder.Default: sem isso o Lombok ignoraria o valor inicial no builder.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private SituacaoEquipamento situacao = SituacaoEquipamento.EM_USO;

    @Column(columnDefinition = "TEXT")
    private String observacao;

    // Aparece na tela de reserva para qualquer pessoa da unidade (o responsável liga; padrão: não).
    @Builder.Default
    @Column(nullable = false)
    private boolean reservavel = false;

    // Só preenchidos quando o equipamento é baixado.
    @Column(name = "data_baixa")
    private LocalDate dataBaixa;

    @Column(name = "motivo_baixa", columnDefinition = "TEXT")
    private String motivoBaixa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "criado_por")
    private Usuario criadoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    /** Gera o publicId e carimba as datas de auditoria antes do primeiro INSERT. */
    @PrePersist
    private void aoCriar() {
        if (publicId == null) {
            publicId = UUID.randomUUID();
        }
        LocalDateTime agora = LocalDateTime.now();
        if (criadoEm == null) {
            criadoEm = agora;
        }
        if (atualizadoEm == null) {
            atualizadoEm = agora;
        }
        if (situacao == null) {
            situacao = SituacaoEquipamento.EM_USO;
        }
    }

    /** Atualiza o carimbo de modificação a cada UPDATE. */
    @PreUpdate
    private void aoAtualizar() {
        atualizadoEm = LocalDateTime.now();
    }
}
