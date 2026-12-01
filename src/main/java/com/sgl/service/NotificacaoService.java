package com.sgl.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.dto.response.NotificacaoResponseDTO;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Notificacao;
import com.sgl.repository.NotificacaoRepository;
import com.sgl.security.CurrentUser;

import lombok.RequiredArgsConstructor;

/**
 * The session user's own notifications. Personal data: every operation is scoped to the session
 * user and independent of the Unidade in operation.
 */
@Service
@RequiredArgsConstructor
public class NotificacaoService {

    static final int TAMANHO_PADRAO = 20;
    static final int TAMANHO_MAXIMO = 100;

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    private final NotificacaoRepository notificacaoRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<NotificacaoResponseDTO> listar(boolean somenteNaoLidas, int page, int size) {
        UUID usuarioId = CurrentUser.get().publicId();
        // Capped so a client cannot pull the whole table in one request.
        int tamanho = size <= 0 ? TAMANHO_PADRAO : Math.min(size, TAMANHO_MAXIMO);
        PageRequest pagina = PageRequest.of(Math.max(page, 0), tamanho);
        List<Notificacao> notificacoes = somenteNaoLidas
                ? notificacaoRepository.findByDestinatarioPublicIdAndLidaEmIsNullOrderByCriadaEmDesc(usuarioId, pagina)
                : notificacaoRepository.findByDestinatarioPublicIdOrderByCriadaEmDesc(usuarioId, pagina);
        return notificacoes.stream().map(NotificacaoResponseDTO::de).toList();
    }

    @Transactional(readOnly = true)
    public long contarNaoLidas() {
        return notificacaoRepository.countByDestinatarioPublicIdAndLidaEmIsNull(CurrentUser.get().publicId());
    }

    @Transactional
    public void marcarComoLida(UUID id) {
        // Not-found for another user's notification too, so its existence is not disclosed.
        Notificacao notificacao = notificacaoRepository
                .findByPublicIdAndDestinatarioPublicId(id, CurrentUser.get().publicId())
                .orElseThrow(() -> new ResourceNotFoundException("Notificação não encontrada."));
        if (notificacao.getLidaEm() == null) {
            notificacao.setLidaEm(agora());
        }
    }

    @Transactional
    public int marcarTodasComoLidas() {
        return notificacaoRepository.marcarTodasComoLidas(CurrentUser.get().publicId(), agora());
    }

    // Same São Paulo wall-clock convention as Notificacao.criadaEm, so read/created times compare.
    private LocalDateTime agora() {
        return LocalDateTime.now(clock.withZone(SAO_PAULO));
    }
}
