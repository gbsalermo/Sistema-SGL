package com.sgl.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.sgl.model.enums.AgrupamentoRelatorioManutencao;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;

/**
 * Relatório "Manutenções": repete os filtros aplicados (para o cabeçalho do PDF/XLSX),
 * traz o total geral e os grupos.
 *
 * @param laboratorioNome null quando cobre todos os laboratórios da unidade
 * @param total           totais de todas as linhas; {@code itens} vem vazio
 */
public record RelatorioManutencoesResponseDTO(
        LocalDateTime geradoEm,
        LocalDate inicio,
        LocalDate fim,
        String laboratorioNome,
        String equipamentoNome,
        TipoManutencao tipo,
        StatusManutencao status,
        SituacaoPrazo situacaoPrazo,
        AgrupamentoRelatorioManutencao agrupamento,
        GrupoRelatorioManutencaoDTO total,
        List<GrupoRelatorioManutencaoDTO> grupos) {
}
