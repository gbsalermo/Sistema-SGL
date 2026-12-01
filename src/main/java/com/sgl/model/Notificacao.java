package com.sgl.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import com.sgl.model.enums.TipoReferenciaNotificacao;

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
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** In-app notification (bell) addressed to a single user. */
@Entity
@Table(name = "notificacoes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notificacao implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destinatario_id", nullable = false)
    private Usuario destinatario;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(nullable = false, length = 500)
    private String mensagem;

    @Enumerated(EnumType.STRING)
    @Column(name = "referencia_tipo", length = 20)
    private TipoReferenciaNotificacao referenciaTipo;

    @Column(name = "referencia_id")
    private UUID referenciaId;

    // null = not read yet.
    @Column(name = "lida_em")
    private LocalDateTime lidaEm;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private LocalDateTime criadaEm;

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @PrePersist
    private void aoCriar() {
        if (publicId == null) {
            publicId = UUID.randomUUID();
        }
        if (criadaEm == null) {
            // App convention: São Paulo wall-clock time (as PrazoManutencao), whatever the JVM zone; lidaEm follows it.
            criadaEm = LocalDateTime.now(SAO_PAULO);
        }
    }
}
