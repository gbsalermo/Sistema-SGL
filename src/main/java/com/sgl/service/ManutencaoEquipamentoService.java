package com.sgl.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.dto.request.AgendamentoManutencaoRequestDTO;
import com.sgl.dto.request.CancelamentoManutencaoRequestDTO;
import com.sgl.dto.request.ConclusaoManutencaoRequestDTO;
import com.sgl.dto.request.InicioManutencaoRequestDTO;
import com.sgl.dto.request.ManutencaoEquipamentoRequestDTO;
import com.sgl.dto.request.ReagendamentoManutencaoRequestDTO;
import com.sgl.dto.response.ManutencaoEquipamentoResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.PlanoManutencaoEquipamento;
import com.sgl.model.Usuario;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.CurrentUser;
import com.sgl.tenant.TenantContext;

import lombok.RequiredArgsConstructor;

/**
 * Registro, edição, conclusão e cancelamento de manutenções de equipamentos.
 *
 * <p>Depois de TODA escrita a situação do equipamento é recalculada: ele fica EM_MANUTENCAO
 * enquanto existir qualquer manutenção ABERTA que o deixe parado, e volta a EM_USO quando
 * a última for concluída ou cancelada.
 */
@Service
@RequiredArgsConstructor
public class ManutencaoEquipamentoService {

    private final ManutencaoEquipamentoRepository manutencaoRepository;
    private final EquipamentoRepository equipamentoRepository;
    private final EquipamentoService equipamentoService;
    private final UsuarioRepository usuarioRepository;
    private final AcessoLaboratorioPolicy acessoPolicy;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<ManutencaoEquipamentoResponseDTO> listarPorEquipamento(UUID equipamentoId) {
        // buscarEntidade já limita à unidade atual (404 para equipamento de outra unidade).
        Equipamento equipamento = equipamentoService.buscarEntidade(equipamentoId);
        // O histórico segue a mesma regra da ficha: só quem pode ver o laboratório do equipamento.
        acessoPolicy.exigirPodeVer(equipamento.getLaboratorio());
        List<ManutencaoEquipamento> todas = manutencaoRepository
                .findByEquipamentoIdOrderByDataAberturaDescCriadoEmDesc(equipamento.getId());
        // Agendadas primeiro (a mais próxima no topo); depois o histórico, da mais recente para a mais antiga.
        // A agendada ainda não tem dataAbertura, por isso a ordenação é feita aqui e não na consulta.
        List<ManutencaoEquipamento> agendadas = todas.stream()
                .filter(ManutencaoEquipamentoService::pendente)
                .sorted(Comparator.comparing(ManutencaoEquipamento::getDataPrevista,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        // Demais (inclusive AGENDADA já cancelada): pela data em que "aconteceram" = abertura ou, na falta,
        // a data prevista; mais recente primeiro, nulos por último. sorted() é estável: empates mantêm a ordem da consulta.
        List<ManutencaoEquipamento> demais = todas.stream()
                .filter(m -> !pendente(m))
                .sorted(Comparator.comparing(
                        (ManutencaoEquipamento m) -> m.getDataAbertura() != null ? m.getDataAbertura() : m.getDataPrevista(),
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        LocalDate hoje = PrazoManutencao.hoje(clock);
        return java.util.stream.Stream.concat(agendadas.stream(), demais.stream())
                .map(m -> new ManutencaoEquipamentoResponseDTO(m, hoje))
                .toList();
    }

    /** Agendada que ainda vale (não foi cancelada): é a que fica no topo da lista. */
    private static boolean pendente(ManutencaoEquipamento m) {
        return m.getStatus() == StatusManutencao.AGENDADA;
    }

    @Transactional
    public ManutencaoEquipamentoResponseDTO agendar(UUID equipamentoId, AgendamentoManutencaoRequestDTO dto) {
        Equipamento equipamento = equipamentoService.buscarEntidade(equipamentoId);
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        if (equipamento.getSituacao() == SituacaoEquipamento.INATIVO) {
            throw new BusinessRuleException("Equipamento baixado não pode receber manutenção.");
        }

        ManutencaoEquipamento agendada = AgendamentoManutencao.avulsa(
                equipamento, dto.getTipo(), dto.getDataPrevista(), usuarioDaSessao());
        agendada.setDescricaoProblema(textoOuNulo(dto.getDescricaoProblema()));
        return salvar(agendada, equipamento);
    }

    /** AGENDADA -> ABERTA: a manutenção começou. A dataPrevista fica, para o prazo continuar valendo. */
    @Transactional
    public ManutencaoEquipamentoResponseDTO iniciar(UUID manutencaoId, InicioManutencaoRequestDTO dto) {
        ManutencaoEquipamento manutencao = buscarManutencao(manutencaoId);
        Equipamento equipamento = manutencao.getEquipamento();
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        exigirAgendada(manutencao, "iniciada");

        manutencao.setStatus(StatusManutencao.ABERTA);
        manutencao.setDataAbertura(dto.getDataAbertura());
        manutencao.setEquipamentoParado(dto.isEquipamentoParado());
        // Só sobrescreve se vier texto: não apaga o problema descrito ao agendar.
        if (textoOuNulo(dto.getDescricaoProblema()) != null) {
            manutencao.setDescricaoProblema(textoOuNulo(dto.getDescricaoProblema()));
        }
        return salvar(manutencao, equipamento);
    }

    @Transactional
    public ManutencaoEquipamentoResponseDTO reagendar(UUID manutencaoId, ReagendamentoManutencaoRequestDTO dto) {
        ManutencaoEquipamento manutencao = buscarManutencao(manutencaoId);
        Equipamento equipamento = manutencao.getEquipamento();
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        exigirAgendada(manutencao, "reagendada");

        manutencao.setDataPrevista(dto.getDataPrevista());
        return salvar(manutencao, equipamento);
    }

    @Transactional
    public ManutencaoEquipamentoResponseDTO registrar(UUID equipamentoId, ManutencaoEquipamentoRequestDTO dto) {
        Equipamento equipamento = equipamentoService.buscarEntidade(equipamentoId);
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        if (equipamento.getSituacao() == SituacaoEquipamento.INATIVO) {
            throw new BusinessRuleException("Equipamento inativo não pode receber manutenção.");
        }

        ManutencaoEquipamento manutencao = new ManutencaoEquipamento();
        manutencao.setPublicId(UUID.randomUUID());
        manutencao.setEquipamento(equipamento);
        // Fotografia: o laboratório de hoje, para o histórico não mudar se o equipamento mudar de lab.
        manutencao.setLaboratorio(equipamento.getLaboratorio());
        manutencao.setRegistradoPor(usuarioDaSessao());
        preencher(manutencao, dto);
        manutencao.setStatus(dto.getDataConclusao() != null ? StatusManutencao.CONCLUIDA : StatusManutencao.ABERTA);
        validarConclusao(manutencao);

        return salvar(manutencao, equipamento);
    }

    @Transactional
    public ManutencaoEquipamentoResponseDTO atualizar(UUID manutencaoId, ManutencaoEquipamentoRequestDTO dto) {
        ManutencaoEquipamento manutencao = buscarManutencao(manutencaoId);
        Equipamento equipamento = manutencao.getEquipamento();
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        if (manutencao.getStatus() == StatusManutencao.CANCELADA) {
            throw new BusinessRuleException("Manutenção cancelada não pode ser editada.");
        }
        if (manutencao.getStatus() == StatusManutencao.AGENDADA) {
            throw new BusinessRuleException("Manutenção agendada: use iniciar, reagendar ou cancelar.");
        }

        // Manutenção de plano mantém o tipo do plano: um tipo diferente vindo no PUT é ignorado.
        var tipoDoPlano = manutencao.getPlano() != null ? manutencao.getTipo() : null;
        preencher(manutencao, dto);
        if (tipoDoPlano != null) {
            manutencao.setTipo(tipoDoPlano);
        }
        // Informar a data de conclusão numa manutenção aberta equivale a concluí-la.
        boolean concluiu = manutencao.getStatus() == StatusManutencao.ABERTA && dto.getDataConclusao() != null;
        if (concluiu) {
            manutencao.setStatus(StatusManutencao.CONCLUIDA);
        }
        validarConclusao(manutencao);

        ManutencaoEquipamentoResponseDTO resposta = salvar(manutencao, equipamento);
        // Concluir por aqui também mantém o plano vivo: agenda a próxima a partir da conclusão real.
        if (concluiu) {
            gerarProximaSeCabivel(manutencao, manutencao.getDataConclusao());
        }
        return resposta;
    }

    @Transactional
    public ManutencaoEquipamentoResponseDTO concluir(UUID manutencaoId, ConclusaoManutencaoRequestDTO dto) {
        ManutencaoEquipamento manutencao = buscarManutencao(manutencaoId);
        Equipamento equipamento = manutencao.getEquipamento();
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        exigirAbertaOuAgendada(manutencao, "concluída");

        // Concluir direto uma AGENDADA: ela ainda não tem abertura, então usa a informada
        // ou, na falta, a própria data de conclusão (manutenção feita no mesmo dia).
        if (manutencao.getStatus() == StatusManutencao.AGENDADA) {
            manutencao.setDataAbertura(dto.getDataAbertura() != null ? dto.getDataAbertura() : dto.getDataConclusao());
        }
        manutencao.setDataConclusao(dto.getDataConclusao());
        manutencao.setServicoRealizado(textoOuNulo(dto.getServicoRealizado()));
        // Campos opcionais: só sobrescreve o que veio preenchido.
        if (dto.getExecutorTipo() != null) {
            manutencao.setExecutorTipo(dto.getExecutorTipo());
        }
        if (textoOuNulo(dto.getEmpresaExecutora()) != null) {
            manutencao.setEmpresaExecutora(textoOuNulo(dto.getEmpresaExecutora()));
        }
        if (textoOuNulo(dto.getTecnico()) != null) {
            manutencao.setTecnico(textoOuNulo(dto.getTecnico()));
        }
        if (textoOuNulo(dto.getNumeroOsNf()) != null) {
            manutencao.setNumeroOsNf(textoOuNulo(dto.getNumeroOsNf()));
        }
        if (dto.getCusto() != null) {
            manutencao.setCusto(dto.getCusto());
        }
        manutencao.setStatus(StatusManutencao.CONCLUIDA);
        validarConclusao(manutencao);

        ManutencaoEquipamentoResponseDTO resposta = salvar(manutencao, equipamento);
        // Próxima data do plano = data REAL de conclusão + periodicidade.
        gerarProximaSeCabivel(manutencao, manutencao.getDataConclusao());
        return resposta;
    }

    @Transactional
    public ManutencaoEquipamentoResponseDTO cancelar(UUID manutencaoId, CancelamentoManutencaoRequestDTO dto) {
        ManutencaoEquipamento manutencao = buscarManutencao(manutencaoId);
        Equipamento equipamento = manutencao.getEquipamento();
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        exigirAbertaOuAgendada(manutencao, "cancelada");

        manutencao.setStatus(StatusManutencao.CANCELADA);
        manutencao.setMotivoCancelamento(textoOuNulo(dto.getMotivo()));

        ManutencaoEquipamentoResponseDTO resposta = salvar(manutencao, equipamento);
        // Cancelar uma ocorrência do plano = "pular": a próxima sai da data que era a prevista
        // (ou, sem ela, da abertura) + periodicidade.
        LocalDate base = manutencao.getDataPrevista() != null ? manutencao.getDataPrevista() : manutencao.getDataAbertura();
        gerarProximaSeCabivel(manutencao, base);
        return resposta;
    }

    /**
     * Cria a próxima AGENDADA do plano. Só cria se: a manutenção tem plano, o plano está ativo,
     * o equipamento não foi baixado e o plano ainda não tem outra AGENDADA (nunca duas por plano).
     */
    private void gerarProximaSeCabivel(ManutencaoEquipamento origem, LocalDate base) {
        PlanoManutencaoEquipamento plano = origem.getPlano();
        Equipamento equipamento = origem.getEquipamento();
        if (plano == null || !plano.isAtivo() || base == null
                || equipamento.getSituacao() == SituacaoEquipamento.INATIVO) {
            return;
        }
        if (manutencaoRepository.existsByPlanoIdAndStatus(plano.getId(), StatusManutencao.AGENDADA)) {
            return;
        }
        LocalDate proxima = base.plusMonths(plano.getPeriodicidadeMeses());
        manutencaoRepository.saveAndFlush(AgendamentoManutencao.doPlano(plano, proxima, usuarioDaSessao()));
    }

    /**
     * Grava a manutenção com flush (para a consulta seguinte enxergar a mudança) e recalcula
     * a situação do equipamento, persistindo-o explicitamente.
     */
    private ManutencaoEquipamentoResponseDTO salvar(ManutencaoEquipamento manutencao, Equipamento equipamento) {
        ManutencaoEquipamento salva = manutencaoRepository.saveAndFlush(manutencao);
        recalcularSituacao(equipamento);
        equipamentoRepository.save(equipamento);
        return new ManutencaoEquipamentoResponseDTO(salva, PrazoManutencao.hoje(clock));
    }

    // Situação automática: parado enquanto existir QUALQUER manutenção aberta que o deixe parado.
    private void recalcularSituacao(Equipamento e) {
        if (e.getSituacao() == SituacaoEquipamento.INATIVO) {
            return;
        }
        boolean parado = manutencaoRepository
                .existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(e.getId(), StatusManutencao.ABERTA);
        e.setSituacao(parado ? SituacaoEquipamento.EM_MANUTENCAO : SituacaoEquipamento.EM_USO);
    }

    /** Copia os campos do DTO (com trim e vazio -> null). Status e vínculos ficam a cargo de quem chama. */
    private void preencher(ManutencaoEquipamento m, ManutencaoEquipamentoRequestDTO dto) {
        m.setTipo(dto.getTipo());
        m.setDataAbertura(dto.getDataAbertura());
        m.setDataConclusao(dto.getDataConclusao());
        m.setEquipamentoParado(dto.isEquipamentoParado());
        m.setDescricaoProblema(textoOuNulo(dto.getDescricaoProblema()));
        m.setServicoRealizado(textoOuNulo(dto.getServicoRealizado()));
        m.setExecutorTipo(dto.getExecutorTipo());
        m.setEmpresaExecutora(textoOuNulo(dto.getEmpresaExecutora()));
        m.setTecnico(textoOuNulo(dto.getTecnico()));
        m.setNumeroOsNf(textoOuNulo(dto.getNumeroOsNf()));
        m.setCusto(dto.getCusto());
    }

    /** Regras de uma manutenção concluída: serviço informado e conclusão não anterior à abertura. */
    private void validarConclusao(ManutencaoEquipamento m) {
        if (m.getStatus() != StatusManutencao.CONCLUIDA) {
            return;
        }
        if (m.getDataConclusao() == null) {
            throw new BusinessRuleException("Informe a data de conclusão para uma manutenção concluída.");
        }
        if (m.getServicoRealizado() == null) {
            throw new BusinessRuleException(
                    "Informe o serviço realizado para registrar a manutenção como concluída.");
        }
        if (m.getDataAbertura() != null
                && m.getDataConclusao().isBefore(m.getDataAbertura())) {
            throw new BusinessRuleException("A data de conclusão não pode ser anterior à data de abertura.");
        }
    }

    private static void exigirAbertaOuAgendada(ManutencaoEquipamento m, String acao) {
        if (m.getStatus() != StatusManutencao.ABERTA && m.getStatus() != StatusManutencao.AGENDADA) {
            throw new BusinessRuleException("Somente manutenção aberta ou agendada pode ser " + acao + ".");
        }
    }

    private static void exigirAgendada(ManutencaoEquipamento m, String acao) {
        if (m.getStatus() != StatusManutencao.AGENDADA) {
            throw new BusinessRuleException("Somente manutenção agendada pode ser " + acao + ".");
        }
    }

    /** Busca a manutenção já limitada à unidade atual (404 para a de outra unidade). */
    private ManutencaoEquipamento buscarManutencao(UUID id) {
        UUID unidadeId = unidadeAtual();
        return manutencaoRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(id, unidadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Manutenção", id));
    }

    /**
     * Usuário da sessão, buscado SEM filtro de unidade: um administrador geral operando outra
     * unidade continua podendo registrar. registrado_por é obrigatório, então nunca gravamos nulo.
     */
    private Usuario usuarioDaSessao() {
        UUID publicId = CurrentUser.get().publicId();
        return usuarioRepository.findByPublicId(publicId)
                .orElseThrow(() -> new BusinessRuleException(
                        "Não foi possível identificar o usuário da sessão para registrar a manutenção."));
    }

    private static String textoOuNulo(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.trim();
        return limpo.isEmpty() ? null : limpo;
    }

    private UUID unidadeAtual() {
        if (!TenantContext.ativo()) {
            throw new BusinessRuleException("Cabeçalho X-SGL-Unidade-Id é obrigatório para esta operação.");
        }
        return TenantContext.unidadeAtual().orElseThrow();
    }
}
