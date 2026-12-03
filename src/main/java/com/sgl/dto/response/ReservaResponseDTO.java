package com.sgl.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Uma reserva, como a grade e "Minhas reservas" mostram.
 *
 * @param minha                 a reserva é da pessoa da sessão
 * @param podeCancelar          a pessoa da sessão pode cancelar agora (dona, responsável ou gestão; antes do início)
 * @param conflitaComManutencao caiu num dia em que o equipamento ficou parado em manutenção
 */
public record ReservaResponseDTO(
        UUID id,
        UUID equipamentoId,
        String equipamentoNome,
        String laboratorioNome,
        LocalDateTime inicio,
        LocalDateTime fim,
        String usuarioNome,
        boolean minha,
        boolean podeCancelar,
        String observacao,
        boolean conflitaComManutencao) {
}
