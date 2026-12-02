package com.sgl.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Ledger of maintenance alerts already sent. The unique key is also declared here (not only
 * in Flyway) so the H2 schema used by tests enforces it too.
 */
@Entity
@Table(name = "alertas_manutencao_enviados",
        uniqueConstraints = @UniqueConstraint(name = "uk_alertas_manutencao_enviados",
                columnNames = { "manutencao_id", "tipo_alerta", "data_prevista" }))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertaManutencaoEnviado implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manutencao_id", nullable = false)
    private ManutencaoEquipamento manutencao;

    @Column(name = "tipo_alerta", nullable = false, length = 30)
    private String tipoAlerta;

    // Planned date in force when the alert was sent: rescheduling allows a fresh alert.
    @Column(name = "data_prevista", nullable = false)
    private LocalDate dataPrevista;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @PrePersist
    private void aoCriar() {
        if (criadoEm == null) {
            criadoEm = LocalDateTime.now();
        }
    }
}
