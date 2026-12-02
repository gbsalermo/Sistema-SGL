package com.sgl.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.sgl.model.enums.ExecutorManutencao;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;

/**
 * Uma linha do relatório "Manutenções".
 *
 * @param diasParado       dias entre a abertura e a conclusão (ou hoje, se aberta) quando o equipamento
 *                         ficou parado; 0 nos demais casos
 * @param situacaoPrazo    só para AGENDADA/ABERTA com data prevista; null nos demais
 * @param concluidaNoPrazo só para PREVENTIVA/CALIBRACAO concluída com data prevista; null nos demais
 */
public record ItemRelatorioManutencaoDTO(
        UUID id,
        String equipamentoNome,
        String laboratorioNome,
        TipoManutencao tipo,
        StatusManutencao status,
        LocalDate dataPrevista,
        LocalDate dataAbertura,
        LocalDate dataConclusao,
        boolean equipamentoParado,
        long diasParado,
        BigDecimal custo,
        ExecutorManutencao executorTipo,
        String empresaExecutora,
        String numeroOsNf,
        SituacaoPrazo situacaoPrazo,
        Boolean concluidaNoPrazo) {
}
