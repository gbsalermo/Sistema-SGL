package com.sgl.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.sgl.model.enums.ExecutorManutencao;
import com.sgl.model.enums.StatusManutencao;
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
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Manutenção (ou agendamento) de um equipamento.
 * O campo "laboratorio" é uma fotografia do laboratório no momento do registro:
 * se o equipamento mudar de laboratório depois, os relatórios antigos não mudam.
 */
@Entity
@Table(name = "manutencoes_equipamento")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ManutencaoEquipamento implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipamento_id", nullable = false)
    private Equipamento equipamento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "laboratorio_id", nullable = false)
    private Laboratorio laboratorio;

    // Plano que originou esta manutenção (null = manutenção avulsa).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plano_id")
    private PlanoManutencaoEquipamento plano;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoManutencao tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusManutencao status;

    @Column(name = "data_prevista")
    private LocalDate dataPrevista;

    @Column(name = "data_abertura")
    private LocalDate dataAbertura;

    @Column(name = "data_conclusao")
    private LocalDate dataConclusao;

    // Indica se o equipamento fica indisponível enquanto a manutenção estiver aberta.
    @Column(name = "equipamento_parado", nullable = false)
    private boolean equipamentoParado;

    @Column(name = "descricao_problema", columnDefinition = "TEXT")
    private String descricaoProblema;

    @Column(name = "servico_realizado", columnDefinition = "TEXT")
    private String servicoRealizado;

    @Enumerated(EnumType.STRING)
    @Column(name = "executor_tipo", length = 10)
    private ExecutorManutencao executorTipo;

    @Column(name = "empresa_executora", length = 150)
    private String empresaExecutora;

    @Column(length = 150)
    private String tecnico;

    @Column(name = "numero_os_nf", length = 50)
    private String numeroOsNf;

    @Column(precision = 12, scale = 2)
    private BigDecimal custo;

    @Column(name = "motivo_cancelamento", columnDefinition = "TEXT")
    private String motivoCancelamento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por", nullable = false)
    private Usuario registradoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    /**
     * Optimistic lock: concluding and cancelling the same maintenance at nearly the same time
     * would otherwise let the last write win silently (e.g. a cancelled maintenance that still
     * scheduled the next one). With the version, the second write fails and the API answers 409.
     */
    @Version
    @Column(nullable = false)
    private Long versao;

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
