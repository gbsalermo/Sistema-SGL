package com.sgl.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sgl.model.Notificacao;

public interface NotificacaoRepository extends JpaRepository<Notificacao, Long> {

    List<Notificacao> findByDestinatarioPublicIdOrderByCriadaEmDesc(UUID destinatarioPublicId, Pageable pageable);

    List<Notificacao> findByDestinatarioPublicIdAndLidaEmIsNullOrderByCriadaEmDesc(UUID destinatarioPublicId,
            Pageable pageable);

    long countByDestinatarioPublicIdAndLidaEmIsNull(UUID destinatarioPublicId);

    // Filtering by recipient here makes it impossible to read or mark another user's notification.
    Optional<Notificacao> findByPublicIdAndDestinatarioPublicId(UUID publicId, UUID destinatarioPublicId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Notificacao n set n.lidaEm = :agora "
            + "where n.destinatario.publicId = :destinatarioId and n.lidaEm is null")
    int marcarTodasComoLidas(@Param("destinatarioId") UUID destinatarioId, @Param("agora") LocalDateTime agora);
}
