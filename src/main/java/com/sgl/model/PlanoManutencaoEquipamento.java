package com.sgl.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

import com.sgl.model.enums.TipoManutencao;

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
 * Plano de manutenção periódica de um equipamento ("calibrar a cada 12 meses").
 * A próxima data é sempre a data real de conclusão da última manutenção + periodicidade.
 * Só PREVENTIVA, CALIBRACAO e VERIFICACAO são aceitas (corretiva nunca é periódica).
 */
@Entity
@Table(name = "planos_manutencao_equipamento")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanoManutencaoEquipamento implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipamento_id", nullable = false)
    private Equipamento equipamento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoManutencao tipo;

    // De quantos em quantos meses a manutenção se repete (1 a 120).
    @Column(name = "periodicidade_meses", nullable = false)
    private Short periodicidadeMeses;

    // Quantos dias antes do vencimento o item passa a ser "próxima" (1 a 365).
    @Column(name = "antecedencia_aviso_dias", nullable = false)
    @Builder.Default
    private Short antecedenciaAvisoDias = 30;

    @Column(length = 255)
    private String descricao;

    // Plano suspenso (false) não gera novos agendamentos.
    @Column(nullable = false)
    @Builder.Default
    private boolean ativo = true;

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
    }

    /** Atualiza o carimbo de modificação a cada UPDATE. */
    @PreUpdate
    private void aoAtualizar() {
        atualizadoEm = LocalDateTime.now();
    }
}
