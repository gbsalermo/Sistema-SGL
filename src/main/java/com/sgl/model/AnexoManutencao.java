package com.sgl.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Arquivo anexado a uma manutenção (certificado, laudo, nota fiscal...).
 *
 * <p>O conteúdo fica em disco ({@code caminhoArmazenamento}, relativo à pasta configurada em
 * {@code sgl.anexos.diretorio}); aqui ficam só os dados para listar e baixar.
 */
@Entity
@Table(name = "anexos_manutencao")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnexoManutencao implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manutencao_id", nullable = false)
    private ManutencaoEquipamento manutencao;

    // Nome com que o arquivo chegou: só para mostrar e para o download, nunca para o disco.
    @Column(name = "nome_original", nullable = false, length = 255)
    private String nomeOriginal;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "tamanho_bytes", nullable = false)
    private Long tamanhoBytes;

    @Column(name = "caminho_armazenamento", nullable = false, unique = true, length = 255)
    private String caminhoArmazenamento;

    // Quem enviou (opcional: o administrador geral operando outra unidade fica sem registro).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enviado_por_id")
    private Usuario enviadoPor;

    @Column(name = "enviado_em", nullable = false)
    private LocalDateTime enviadoEm;

    /** Gera o publicId e carimba a data de envio antes do INSERT. */
    @PrePersist
    private void aoCriar() {
        if (publicId == null) {
            publicId = UUID.randomUUID();
        }
        if (enviadoEm == null) {
            enviadoEm = LocalDateTime.now();
        }
    }
}
