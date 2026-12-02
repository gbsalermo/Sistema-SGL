package com.sgl.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.sgl.model.enums.TipoManutencao;

/**
 * Um grupo do relatório de manutenções (um equipamento ou um laboratório) com os seus totais.
 * O total geral do relatório usa este mesmo formato, com a lista de itens vazia.
 *
 * @param id                identificador do equipamento ou do laboratório do grupo (null no total geral);
 *                          o nome não serve de chave, porque dois equipamentos podem ter o mesmo nome
 * @param nome              rótulo do grupo (no equipamento, com patrimônio ou nº de série quando houver)
 * @param quantidadePorTipo sempre com os quatro tipos (zero quando não há)
 * @param custoTotal        soma dos custos; custo não informado conta como zero
 * @param percentualNoPrazo % de preventivas/calibrações concluídas até a data prevista (uma casa
 *                          decimal); null quando o grupo não tem nenhuma delas para comparar
 */
public record GrupoRelatorioManutencaoDTO(
        UUID id,
        String nome,
        long quantidade,
        Map<TipoManutencao, Long> quantidadePorTipo,
        BigDecimal custoTotal,
        long diasParado,
        BigDecimal percentualNoPrazo,
        List<ItemRelatorioManutencaoDTO> itens) {
}
