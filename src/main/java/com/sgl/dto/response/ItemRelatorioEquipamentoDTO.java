package com.sgl.dto.response;

import java.time.LocalDate;
import java.util.UUID;

import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;

/**
 * Uma linha do relatório "Equipamentos por laboratório".
 *
 * @param ultimaManutencao    data de conclusão da manutenção concluída mais recente (null se nunca houve)
 * @param proximaDataPrevista menor data prevista entre as manutenções agendadas/abertas
 * @param situacaoPrazo       pior situação de prazo entre elas (null se não há pendente)
 */
public record ItemRelatorioEquipamentoDTO(
        UUID id,
        String nome,
        String marca,
        String modelo,
        Short anoFabricacao,
        String numeroSerie,
        String patrimonio,
        String laboratorioNome,
        SituacaoEquipamento situacao,
        LocalDate ultimaManutencao,
        LocalDate proximaDataPrevista,
        SituacaoPrazo situacaoPrazo) {
}
