package com.sgl.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.dto.response.ItemPainelManutencaoDTO;
import com.sgl.dto.response.PainelManutencoesResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.model.Equipamento;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.security.PapelPolicy;
import com.sgl.security.AuthenticatedUser;
import com.sgl.security.CurrentUser;
import com.sgl.tenant.TenantContext;

import lombok.RequiredArgsConstructor;

/**
 * Monta o painel de manutenções: o que está atrasado e o que vence dentro da antecedência.
 *
 * <p>Escopo: gestão enxerga a unidade inteira; os demais só os laboratórios pelos quais são
 * responsáveis; quem não tem nem papel nem responsabilidade recebe listas vazias (não é erro).
 */
@Service
@RequiredArgsConstructor
public class PainelManutencaoService {

    private final ManutencaoEquipamentoRepository manutencaoRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PainelManutencoesResponseDTO montar(UUID laboratorioId) {
        if (!TenantContext.ativo()) {
            throw new BusinessRuleException("Cabeçalho X-SGL-Unidade-Id é obrigatório para esta operação.");
        }
        UUID unidadeId = TenantContext.unidadeAtual().orElseThrow();
        AuthenticatedUser ator = CurrentUser.get();
        boolean gestao = PapelPolicy.isGestao(ator.papeis());
        LocalDate hoje = PrazoManutencao.hoje(clock);

        List<ItemPainelManutencaoDTO> atrasadas = new ArrayList<>();
        List<ItemPainelManutencaoDTO> proximas = new ArrayList<>();

        List<ManutencaoEquipamento> pendentes = manutencaoRepository.findAgendaPendente(
                unidadeId, laboratorioId, List.of(StatusManutencao.AGENDADA, StatusManutencao.ABERTA));
        for (ManutencaoEquipamento m : pendentes) {
            Equipamento equipamento = m.getEquipamento();
            // Vale o laboratório ATUAL do equipamento, não a "fotografia" gravada na manutenção.
            var lab = equipamento.getLaboratorio();
            if (equipamento.getSituacao() == SituacaoEquipamento.INATIVO) {
                continue;
            }
            if (!gestao && !ator.isResponsavelPor(lab.getPublicId())) {
                continue;
            }
            SituacaoPrazo situacao = PrazoManutencao.calcular(
                    m.getStatus(), m.getDataPrevista(), PrazoManutencao.antecedenciaDe(m), hoje);
            if (situacao == SituacaoPrazo.NO_PRAZO || situacao == null) {
                continue;
            }
            ItemPainelManutencaoDTO item = new ItemPainelManutencaoDTO(m.getPublicId(),
                    equipamento.getPublicId(), equipamento.getNome(), lab.getPublicId(), lab.getNome(),
                    m.getTipo(), m.getStatus(), m.getDataPrevista(),
                    ChronoUnit.DAYS.between(hoje, m.getDataPrevista()));
            (situacao == SituacaoPrazo.ATRASADA ? atrasadas : proximas).add(item);
        }

        Comparator<ItemPainelManutencaoDTO> porData = Comparator.comparing(ItemPainelManutencaoDTO::getDataPrevista);
        atrasadas.sort(porData);
        proximas.sort(porData);
        return new PainelManutencoesResponseDTO(atrasadas, proximas);
    }
}
