package com.sgl.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.dto.request.PlanoManutencaoRequestDTO;
import com.sgl.dto.request.ReativacaoPlanoRequestDTO;
import com.sgl.dto.response.PlanoManutencaoResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.PlanoManutencaoEquipamento;
import com.sgl.model.Usuario;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.PlanoManutencaoEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.CurrentUser;
import com.sgl.tenant.TenantContext;

import lombok.RequiredArgsConstructor;

/**
 * Cadastro, edição, suspensão e reativação de planos de manutenção periódica.
 *
 * <p>Regra central: um plano ativo tem, no máximo, UMA manutenção AGENDADA. Criar e reativar
 * geram essa agendada; suspender a cancela. A geração da próxima ocorrência ao concluir
 * uma manutenção fica a cargo do serviço de manutenções.
 */
@Service
@RequiredArgsConstructor
public class PlanoManutencaoService {

    private static final String MOTIVO_SUSPENSAO = "Plano de manutenção suspenso.";

    private final PlanoManutencaoEquipamentoRepository planoRepository;
    private final ManutencaoEquipamentoRepository manutencaoRepository;
    private final EquipamentoService equipamentoService;
    private final UsuarioRepository usuarioRepository;
    private final AcessoLaboratorioPolicy acessoPolicy;

    @Transactional(readOnly = true)
    public List<PlanoManutencaoResponseDTO> listar(UUID equipamentoId) {
        // buscarEntidade já limita à unidade atual (404 para equipamento de outra unidade).
        Equipamento equipamento = equipamentoService.buscarEntidade(equipamentoId);
        return planoRepository.findByEquipamentoIdOrderByTipoAscCriadoEmAsc(equipamento.getId())
                .stream()
                .map(this::paraResposta)
                .toList();
    }

    @Transactional
    public PlanoManutencaoResponseDTO criar(UUID equipamentoId, PlanoManutencaoRequestDTO dto) {
        Equipamento equipamento = equipamentoService.buscarEntidade(equipamentoId);
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        exigirEquipamentoAtivo(equipamento);
        if (dto.getTipo() == TipoManutencao.CORRETIVA) {
            throw new BusinessRuleException("Plano de manutenção não pode ser do tipo corretiva.");
        }
        if (dto.getPrimeiraDataPrevista() == null) {
            throw new BusinessRuleException("Informe a data prevista da primeira manutenção do plano.");
        }

        PlanoManutencaoEquipamento plano = new PlanoManutencaoEquipamento();
        plano.setPublicId(UUID.randomUUID());
        plano.setEquipamento(equipamento);
        plano.setTipo(dto.getTipo());
        plano.setAtivo(true);
        preencher(plano, dto);
        PlanoManutencaoEquipamento salvo = planoRepository.saveAndFlush(plano);

        ManutencaoEquipamento agendada = gerarAgendada(salvo, dto.getPrimeiraDataPrevista());
        return new PlanoManutencaoResponseDTO(salvo, agendada.getDataPrevista());
    }

    @Transactional
    public PlanoManutencaoResponseDTO atualizar(UUID planoId, PlanoManutencaoRequestDTO dto) {
        PlanoManutencaoEquipamento plano = buscarPlano(planoId);
        acessoPolicy.exigirPodeGerir(plano.getEquipamento().getLaboratorio());

        // O tipo não muda e a AGENDADA existente não é movida (isso é o reagendamento).
        preencher(plano, dto);
        return paraResposta(planoRepository.saveAndFlush(plano));
    }

    @Transactional
    public PlanoManutencaoResponseDTO desativar(UUID planoId) {
        PlanoManutencaoEquipamento plano = buscarPlano(planoId);
        acessoPolicy.exigirPodeGerir(plano.getEquipamento().getLaboratorio());

        plano.setAtivo(false);
        // Cancela o agendamento pendente, para não aparecer mais na agenda.
        manutencaoRepository.findFirstByPlanoIdAndStatus(plano.getId(), StatusManutencao.AGENDADA)
                .ifPresent(agendada -> {
                    agendada.setStatus(StatusManutencao.CANCELADA);
                    agendada.setMotivoCancelamento(MOTIVO_SUSPENSAO);
                    manutencaoRepository.saveAndFlush(agendada);
                });
        return paraResposta(planoRepository.saveAndFlush(plano));
    }

    @Transactional
    public PlanoManutencaoResponseDTO reativar(UUID planoId, ReativacaoPlanoRequestDTO dto) {
        PlanoManutencaoEquipamento plano = buscarPlano(planoId);
        acessoPolicy.exigirPodeGerir(plano.getEquipamento().getLaboratorio());
        exigirEquipamentoAtivo(plano.getEquipamento());
        if (manutencaoRepository.existsByPlanoIdAndStatus(plano.getId(), StatusManutencao.AGENDADA)) {
            throw new BusinessRuleException("O plano já tem uma manutenção agendada.");
        }

        plano.setAtivo(true);
        PlanoManutencaoEquipamento salvo = planoRepository.saveAndFlush(plano);
        ManutencaoEquipamento agendada = gerarAgendada(salvo, dto.getProximaDataPrevista());
        return new PlanoManutencaoResponseDTO(salvo, agendada.getDataPrevista());
    }

    /** Cria a manutenção AGENDADA do plano: laboratório de hoje, usuário da sessão, sem parar o equipamento. */
    private ManutencaoEquipamento gerarAgendada(PlanoManutencaoEquipamento plano, LocalDate dataPrevista) {
        ManutencaoEquipamento m = new ManutencaoEquipamento();
        m.setPublicId(UUID.randomUUID());
        m.setEquipamento(plano.getEquipamento());
        m.setLaboratorio(plano.getEquipamento().getLaboratorio());
        m.setPlano(plano);
        m.setTipo(plano.getTipo());
        m.setStatus(StatusManutencao.AGENDADA);
        m.setDataPrevista(dataPrevista);
        m.setEquipamentoParado(false);
        m.setRegistradoPor(usuarioDaSessao());
        return manutencaoRepository.saveAndFlush(m);
    }

    /** Copia os campos editáveis; antecedência vazia vira o padrão (30 dias). */
    private void preencher(PlanoManutencaoEquipamento plano, PlanoManutencaoRequestDTO dto) {
        plano.setPeriodicidadeMeses(dto.getPeriodicidadeMeses());
        plano.setAntecedenciaAvisoDias(dto.getAntecedenciaAvisoDias() != null
                ? dto.getAntecedenciaAvisoDias()
                : (short) PrazoManutencao.ANTECEDENCIA_PADRAO_DIAS);
        plano.setDescricao(textoOuNulo(dto.getDescricao()));
    }

    private static void exigirEquipamentoAtivo(Equipamento equipamento) {
        if (equipamento.getSituacao() == SituacaoEquipamento.INATIVO) {
            throw new BusinessRuleException("Equipamento baixado não pode receber plano de manutenção.");
        }
    }

    private PlanoManutencaoResponseDTO paraResposta(PlanoManutencaoEquipamento plano) {
        LocalDate proxima = manutencaoRepository
                .findFirstByPlanoIdAndStatus(plano.getId(), StatusManutencao.AGENDADA)
                .map(ManutencaoEquipamento::getDataPrevista)
                .orElse(null);
        return new PlanoManutencaoResponseDTO(plano, proxima);
    }

    /** Busca o plano já limitado à unidade atual (404 para o de outra unidade). */
    private PlanoManutencaoEquipamento buscarPlano(UUID id) {
        if (!TenantContext.ativo()) {
            throw new BusinessRuleException("Cabeçalho X-SGL-Unidade-Id é obrigatório para esta operação.");
        }
        UUID unidadeId = TenantContext.unidadeAtual().orElseThrow();
        return planoRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(id, unidadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Plano de manutenção", id));
    }

    /** Usuário da sessão, buscado SEM filtro de unidade (registrado_por é obrigatório). */
    private Usuario usuarioDaSessao() {
        UUID publicId = CurrentUser.get().publicId();
        return usuarioRepository.findByPublicId(publicId)
                .orElseThrow(() -> new BusinessRuleException(
                        "Não foi possível identificar o usuário da sessão para agendar a manutenção."));
    }

    private static String textoOuNulo(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.trim();
        return limpo.isEmpty() ? null : limpo;
    }
}
