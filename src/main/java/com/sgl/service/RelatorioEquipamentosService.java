package com.sgl.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.dto.response.GrupoRelatorioManutencaoDTO;
import com.sgl.dto.response.ItemRelatorioEquipamentoDTO;
import com.sgl.dto.response.ItemRelatorioManutencaoDTO;
import com.sgl.dto.response.RelatorioEquipamentosResponseDTO;
import com.sgl.dto.response.RelatorioManutencoesResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.AgrupamentoRelatorioManutencao;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.security.CurrentUser;
import com.sgl.security.PapelPolicy;
import com.sgl.tenant.TenantContext;

import lombok.RequiredArgsConstructor;

/**
 * Monta os relatórios do módulo de equipamentos: "Equipamentos por laboratório" e "Manutenções".
 *
 * <p>Quem pode gerar: a gestão vê a unidade inteira (sem informar laboratório); os demais precisam
 * informar um laboratório que possam ver — mesma regra da leitura das telas
 * ({@link AcessoLaboratorioPolicy#exigirPodeVer}).
 *
 * <p>Os dados vêm de uma consulta por relatório; filtros, agrupamento e totais são feitos aqui em
 * Java. A prévia na tela, o PDF e o XLSX usam este mesmo resultado.
 */
@Service
@RequiredArgsConstructor
public class RelatorioEquipamentosService {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final List<StatusManutencao> PENDENTES = List.of(StatusManutencao.AGENDADA, StatusManutencao.ABERTA);
    // Só estes tipos entram no "% concluídas no prazo": são os que costumam ter data marcada.
    private static final List<TipoManutencao> TIPOS_COM_PRAZO = List.of(TipoManutencao.PREVENTIVA, TipoManutencao.CALIBRACAO);

    private final EquipamentoRepository equipamentoRepository;
    private final ManutencaoEquipamentoRepository manutencaoRepository;
    private final LaboratorioRepository laboratorioRepository;
    private final EquipamentoService equipamentoService;
    private final AcessoLaboratorioPolicy acessoPolicy;
    private final Clock clock;

    // =====================================================================
    // Relatório "Equipamentos por laboratório"
    // =====================================================================

    @Transactional(readOnly = true)
    public RelatorioEquipamentosResponseDTO gerarEquipamentos(UUID laboratorioId, SituacaoEquipamento situacao) {
        UUID unidadeId = unidadeAtual();
        Laboratorio laboratorio = escopo(unidadeId, laboratorioId);
        UUID labDoEscopo = laboratorio == null ? null : laboratorio.getPublicId();
        LocalDate hoje = PrazoManutencao.hoje(clock);

        // Uma única consulta das manutenções do escopo, agrupadas por equipamento (evita N+1).
        Map<UUID, List<ManutencaoEquipamento>> porEquipamento = new LinkedHashMap<>();
        for (ManutencaoEquipamento m : manutencaoRepository.findParaRelatorio(unidadeId, labDoEscopo)) {
            porEquipamento.computeIfAbsent(m.getEquipamento().getPublicId(), k -> new ArrayList<>()).add(m);
        }

        List<ItemRelatorioEquipamentoDTO> itens = new ArrayList<>();
        Map<SituacaoEquipamento, Long> porSituacao = new EnumMap<>(SituacaoEquipamento.class);
        for (SituacaoEquipamento s : SituacaoEquipamento.values()) {
            porSituacao.put(s, 0L);
        }
        for (Equipamento e : equipamentoRepository.findParaRelatorio(unidadeId, labDoEscopo)) {
            if (situacao != null && e.getSituacao() != situacao) {
                continue;
            }
            porSituacao.merge(e.getSituacao(), 1L, Long::sum);
            itens.add(paraItem(e, porEquipamento.getOrDefault(e.getPublicId(), List.of()), hoje));
        }
        return new RelatorioEquipamentosResponseDTO(agora(), laboratorio == null ? null : laboratorio.getNome(),
                situacao, itens.size(), porSituacao, itens);
    }

    private ItemRelatorioEquipamentoDTO paraItem(Equipamento e, List<ManutencaoEquipamento> manutencoes, LocalDate hoje) {
        LocalDate ultima = null;
        LocalDate proxima = null;
        SituacaoPrazo pior = null;
        for (ManutencaoEquipamento m : manutencoes) {
            if (m.getStatus() == StatusManutencao.CONCLUIDA && m.getDataConclusao() != null
                    && (ultima == null || m.getDataConclusao().isAfter(ultima))) {
                ultima = m.getDataConclusao();
            }
            // Mesma regra da lista de equipamentos: menor data e pior situação entre as pendentes.
            if (PENDENTES.contains(m.getStatus()) && m.getDataPrevista() != null) {
                pior = PrazoManutencao.pior(pior, PrazoManutencao.calcular(
                        m.getStatus(), m.getDataPrevista(), PrazoManutencao.antecedenciaDe(m), hoje));
                if (proxima == null || m.getDataPrevista().isBefore(proxima)) {
                    proxima = m.getDataPrevista();
                }
            }
        }
        return new ItemRelatorioEquipamentoDTO(e.getPublicId(), e.getNome(), e.getMarca(), e.getModelo(),
                e.getAnoFabricacao(), e.getNumeroSerie(), e.getPatrimonio(), e.getLaboratorio().getNome(),
                e.getSituacao(), ultima, proxima, pior);
    }

    // =====================================================================
    // Relatório "Manutenções"
    // =====================================================================

    @Transactional(readOnly = true)
    public RelatorioManutencoesResponseDTO gerarManutencoes(LocalDate inicio, LocalDate fim, UUID laboratorioId,
            UUID equipamentoId, TipoManutencao tipo, StatusManutencao status, SituacaoPrazo situacaoPrazo,
            AgrupamentoRelatorioManutencao agrupamento) {
        UUID unidadeId = unidadeAtual();
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new BusinessRuleException("A data final não pode ser anterior à data inicial.");
        }
        AgrupamentoRelatorioManutencao modo = agrupamento == null ? AgrupamentoRelatorioManutencao.EQUIPAMENTO : agrupamento;

        // Com equipamento, o escopo passa a ser o laboratório dele (e é ele que precisa ser visível).
        Equipamento equipamento = null;
        Laboratorio laboratorio;
        if (equipamentoId != null) {
            equipamento = equipamentoService.buscarEntidade(equipamentoId);
            acessoPolicy.exigirPodeVer(equipamento.getLaboratorio());
            laboratorio = equipamento.getLaboratorio();
        } else {
            laboratorio = escopo(unidadeId, laboratorioId);
        }
        UUID labDoEscopo = laboratorio == null ? null : laboratorio.getPublicId();
        LocalDate hoje = PrazoManutencao.hoje(clock);

        List<ItemRelatorioManutencaoDTO> itens = new ArrayList<>();
        // Agrupa pelo id (equipamento ou laboratório), não pelo nome: nomes se repetem ("Estufa" ×2).
        Map<UUID, List<ItemRelatorioManutencaoDTO>> grupos = new LinkedHashMap<>();
        Map<UUID, String> rotulos = new LinkedHashMap<>();
        for (ManutencaoEquipamento m : manutencaoRepository.findParaRelatorio(unidadeId, labDoEscopo)) {
            if (equipamento != null && !equipamento.getPublicId().equals(m.getEquipamento().getPublicId())) {
                continue;
            }
            if ((tipo != null && m.getTipo() != tipo) || (status != null && m.getStatus() != status)
                    || !dentroDoPeriodo(dataDeReferencia(m), inicio, fim)) {
                continue;
            }
            ItemRelatorioManutencaoDTO item = paraItem(m, hoje);
            if (situacaoPrazo != null && item.situacaoPrazo() != situacaoPrazo) {
                continue;
            }
            itens.add(item);
            boolean porLaboratorio = modo == AgrupamentoRelatorioManutencao.LABORATORIO;
            UUID chave = porLaboratorio ? m.getEquipamento().getLaboratorio().getPublicId() : m.getEquipamento().getPublicId();
            rotulos.putIfAbsent(chave, porLaboratorio ? item.laboratorioNome() : rotuloEquipamento(m.getEquipamento()));
            grupos.computeIfAbsent(chave, k -> new ArrayList<>()).add(item);
        }

        List<GrupoRelatorioManutencaoDTO> resultado = new ArrayList<>();
        grupos.forEach((id, lista) -> {
            // Dentro do grupo: mais recente primeiro; sem data de referência por último.
            lista.sort(Comparator.comparing(RelatorioEquipamentosService::dataDeReferencia,
                    Comparator.nullsLast(Comparator.reverseOrder())));
            resultado.add(totalizar(id, rotulos.get(id), lista, true));
        });
        // Grupos em ordem alfabética do rótulo (sem diferenciar maiúsculas); empate pelo id, para ser estável.
        resultado.sort(Comparator.comparing(GrupoRelatorioManutencaoDTO::nome, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(g -> g.id().toString()));
        return new RelatorioManutencoesResponseDTO(agora(), inicio, fim,
                laboratorio == null ? null : laboratorio.getNome(),
                equipamento == null ? null : equipamento.getNome(),
                tipo, status, situacaoPrazo, modo, totalizar(null, "Total", itens, false), resultado);
    }

    private ItemRelatorioManutencaoDTO paraItem(ManutencaoEquipamento m, LocalDate hoje) {
        SituacaoPrazo prazo = PrazoManutencao.calcular(m.getStatus(), m.getDataPrevista(),
                PrazoManutencao.antecedenciaDe(m), hoje);
        return new ItemRelatorioManutencaoDTO(m.getPublicId(), m.getEquipamento().getNome(),
                m.getEquipamento().getLaboratorio().getNome(), m.getTipo(), m.getStatus(), m.getDataPrevista(),
                m.getDataAbertura(), m.getDataConclusao(), m.isEquipamentoParado(), diasParado(m, hoje),
                m.getCusto(), m.getExecutorTipo(), m.getEmpresaExecutora(), m.getNumeroOsNf(), prazo,
                concluidaNoPrazo(m));
    }

    /** Dias com o equipamento parado: da abertura até a conclusão (ou hoje, se ainda aberta). */
    private static long diasParado(ManutencaoEquipamento m, LocalDate hoje) {
        if (!m.isEquipamentoParado() || m.getDataAbertura() == null) {
            return 0;
        }
        LocalDate ate = m.getStatus() == StatusManutencao.CONCLUIDA ? m.getDataConclusao()
                : m.getStatus() == StatusManutencao.ABERTA ? hoje : null;
        return ate == null ? 0 : Math.max(0, ChronoUnit.DAYS.between(m.getDataAbertura(), ate));
    }

    /** true/false só para preventiva/calibração concluída que tinha data prevista; senão null. */
    private static Boolean concluidaNoPrazo(ManutencaoEquipamento m) {
        if (m.getStatus() != StatusManutencao.CONCLUIDA || !TIPOS_COM_PRAZO.contains(m.getTipo())
                || m.getDataPrevista() == null || m.getDataConclusao() == null) {
            return null;
        }
        return !m.getDataConclusao().isAfter(m.getDataPrevista());
    }

    /** Soma as linhas de um grupo; {@code comItens=false} monta o total geral (sem repetir as linhas). */
    private static GrupoRelatorioManutencaoDTO totalizar(UUID id, String nome, List<ItemRelatorioManutencaoDTO> itens,
            boolean comItens) {
        Map<TipoManutencao, Long> porTipo = new EnumMap<>(TipoManutencao.class);
        for (TipoManutencao t : TipoManutencao.values()) {
            porTipo.put(t, 0L);
        }
        BigDecimal custo = BigDecimal.ZERO;
        long dias = 0;
        long base = 0;
        long noPrazo = 0;
        for (ItemRelatorioManutencaoDTO i : itens) {
            porTipo.merge(i.tipo(), 1L, Long::sum);
            custo = custo.add(Objects.requireNonNullElse(i.custo(), BigDecimal.ZERO));
            dias += i.diasParado();
            if (i.concluidaNoPrazo() != null) {
                base++;
                if (i.concluidaNoPrazo()) {
                    noPrazo++;
                }
            }
        }
        // Sem nenhuma preventiva/calibração para comparar, o percentual fica nulo (a tela mostra "—").
        BigDecimal percentual = base == 0 ? null
                : BigDecimal.valueOf(noPrazo * 100L).divide(BigDecimal.valueOf(base), 1, RoundingMode.HALF_UP);
        return new GrupoRelatorioManutencaoDTO(id, nome, itens.size(), porTipo, custo, dias, percentual,
                comItens ? List.copyOf(itens) : List.of());
    }

    /** Rótulo do grupo de um equipamento: o nome e, quando houver, patrimônio ou nº de série. */
    private static String rotuloEquipamento(Equipamento e) {
        if (e.getPatrimonio() != null && !e.getPatrimonio().isBlank()) {
            return e.getNome() + " — patrimônio " + e.getPatrimonio();
        }
        if (e.getNumeroSerie() != null && !e.getNumeroSerie().isBlank()) {
            return e.getNome() + " — nº de série " + e.getNumeroSerie();
        }
        return e.getNome();
    }

    /** A data que posiciona a manutenção no tempo: abertura, senão prevista, senão conclusão. */
    private static LocalDate dataDeReferencia(ManutencaoEquipamento m) {
        return m.getDataAbertura() != null ? m.getDataAbertura()
                : m.getDataPrevista() != null ? m.getDataPrevista() : m.getDataConclusao();
    }

    private static LocalDate dataDeReferencia(ItemRelatorioManutencaoDTO i) {
        return i.dataAbertura() != null ? i.dataAbertura()
                : i.dataPrevista() != null ? i.dataPrevista() : i.dataConclusao();
    }

    /** Período inclusivo nas duas pontas; sem data de referência só entra quando não há período. */
    private static boolean dentroDoPeriodo(LocalDate data, LocalDate inicio, LocalDate fim) {
        if (inicio == null && fim == null) {
            return true;
        }
        if (data == null) {
            return false;
        }
        return (inicio == null || !data.isBefore(inicio)) && (fim == null || !data.isAfter(fim));
    }

    // =====================================================================
    // Apoio
    // =====================================================================

    /**
     * Resolve o laboratório do relatório e confere o acesso. Devolve null quando a gestão pediu a
     * unidade inteira; quem não é gestão precisa escolher um laboratório.
     */
    private Laboratorio escopo(UUID unidadeId, UUID laboratorioId) {
        if (laboratorioId == null) {
            if (!PapelPolicy.isGestao(CurrentUser.get().papeis())) {
                throw new BusinessRuleException("Selecione um laboratório.");
            }
            return null;
        }
        acessoPolicy.exigirPodeVer(laboratorioId);
        return laboratorioRepository.findByPublicIdAndUnidadePublicId(laboratorioId, unidadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Laboratório", laboratorioId));
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(clock.withZone(SAO_PAULO));
    }

    private static UUID unidadeAtual() {
        if (!TenantContext.ativo()) {
            throw new BusinessRuleException("Cabeçalho X-SGL-Unidade-Id é obrigatório para esta operação.");
        }
        return TenantContext.unidadeAtual().orElseThrow();
    }
}
