package com.sgl.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

/** Um anexo de manutenção, como aparece na lista (o conteúdo vem por outra rota). */
public record AnexoManutencaoResponseDTO(
        UUID id,
        String nomeOriginal,
        String contentType,
        long tamanhoBytes,
        String enviadoPorNome,
        LocalDateTime enviadoEm) {
}
