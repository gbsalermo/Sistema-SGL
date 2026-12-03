package com.sgl.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * Tudo o que a grade de reservas precisa para um período: turnos ("07:30-12:00"), dias da semana
 * ("MONDAY"...), antecedência máxima, reservas ativas, bloqueios e avisos de manutenção.
 */
public record AgendaEquipamentoDTO(
        UUID equipamentoId,
        String equipamentoNome,
        String laboratorioNome,
        List<String> turnos,
        List<String> dias,
        int diasAntecedencia,
        List<ReservaResponseDTO> reservas,
        List<BloqueioManutencaoDTO> bloqueios,
        List<AvisoManutencaoDTO> avisos) {
}
