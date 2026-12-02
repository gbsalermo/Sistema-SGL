package com.sgl.dto.response;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.sgl.model.enums.SituacaoEquipamento;

/**
 * Relatório "Equipamentos por laboratório" (prévia na tela e base do PDF/XLSX).
 *
 * @param laboratorioNome null quando o relatório cobre todos os laboratórios da unidade
 * @param situacao        filtro de situação aplicado (null = todas)
 * @param porSituacao     contagem por situação, sempre com as três chaves (zero quando não há)
 */
public record RelatorioEquipamentosResponseDTO(
        LocalDateTime geradoEm,
        String laboratorioNome,
        SituacaoEquipamento situacao,
        long total,
        Map<SituacaoEquipamento, Long> porSituacao,
        List<ItemRelatorioEquipamentoDTO> itens) {
}
