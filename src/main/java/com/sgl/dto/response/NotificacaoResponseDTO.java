package com.sgl.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

import com.sgl.model.Notificacao;
import com.sgl.model.enums.TipoReferenciaNotificacao;

public record NotificacaoResponseDTO(
        UUID id,
        String titulo,
        String mensagem,
        TipoReferenciaNotificacao referenciaTipo,
        UUID referenciaId,
        boolean lida,
        LocalDateTime criadaEm) {

    public static NotificacaoResponseDTO de(Notificacao n) {
        return new NotificacaoResponseDTO(n.getPublicId(), n.getTitulo(), n.getMensagem(),
                n.getReferenciaTipo(), n.getReferenciaId(), n.getLidaEm() != null, n.getCriadaEm());
    }
}
