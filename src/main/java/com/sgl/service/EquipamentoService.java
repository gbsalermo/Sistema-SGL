package com.sgl.service;

import com.sgl.repository.ReservaEquipamentoRepository;
import com.sgl.model.enums.StatusReserva;
import com.sgl.model.Usuario;
import com.sgl.model.ReservaEquipamento;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.dto.request.BaixaEquipamentoRequestDTO;
import com.sgl.dto.request.EquipamentoRequestDTO;
import com.sgl.dto.response.EquipamentoResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.PlanoManutencaoEquipamentoRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.CurrentUser;
import com.sgl.tenant.TenantContext;

import lombok.RequiredArgsConstructor;

/**
 * Cadastro, edição, baixa e exclusão de equipamentos de laboratório.
 *
 * <p>Regras gerais: toda operação exige unidade (tenant) ativa e só enxerga dados dela;
 * a leitura exige que o usuário possa ver o laboratório (gestão, responsável ou membro) e a
 * escrita exige que possa gerir o laboratório do equipamento ({@link AcessoLaboratorioPolicy}).
 */
@Service
@RequiredArgsConstructor
public class EquipamentoService {

    private final EquipamentoRepository equipamentoRepository;
    private final ManutencaoEquipamentoRepository manutencaoRepository;
    private final PlanoManutencaoEquipamentoRepository planoRepository;
    private final LaboratorioRepository laboratorioRepository;
    private final UsuarioRepository usuarioRepository;
    private final AcessoLaboratorioPolicy acessoPolicy;
    private final ReservaEquipamentoRepository reservaRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<EquipamentoResponseDTO> listarPorLaboratorio(UUID laboratorioId) {
        UUID unidadeId = unidadeAtual();
        // Só lista os equipamentos de um laboratório em que a pessoa trabalha (ou se for da gestão).
        acessoPolicy.exigirPodeVer(laboratorioId);
        List<Equipamento> equipamentos = equipamentoRepository
                .findByLaboratorioPublicIdAndLaboratorioUnidadePublicIdOrderByNomeAsc(laboratorioId, unidadeId);
        // UMA consulta da agenda do laboratório, agrupada por equipamento (evita N+1).
        Map<UUID, List<ManutencaoEquipamento>> agenda = agendaPorEquipamento(unidadeId, laboratorioId);
        return equipamentos.stream().map(e -> comPrazo(e, agenda)).toList();
    }

    /** Pendentes (AGENDADA/ABERTA) do laboratório, agrupadas pelo publicId do equipamento. */
    private Map<UUID, List<ManutencaoEquipamento>> agendaPorEquipamento(UUID unidadeId, UUID laboratorioId) {
        return manutencaoRepository
                .findAgendaPendente(unidadeId, laboratorioId,
                        List.of(StatusManutencao.AGENDADA, StatusManutencao.ABERTA))
                .stream()
                .collect(Collectors.groupingBy(m -> m.getEquipamento().getPublicId()));
    }

    /** Monta a resposta com a menor data prevista e a pior situação de prazo do equipamento. */
    private EquipamentoResponseDTO comPrazo(Equipamento equipamento, Map<UUID, List<ManutencaoEquipamento>> agenda) {
        EquipamentoResponseDTO dto = new EquipamentoResponseDTO(equipamento);
        LocalDate hoje = PrazoManutencao.hoje(clock);
        SituacaoPrazo pior = null;
        LocalDate menor = null;
        for (ManutencaoEquipamento m : agenda.getOrDefault(equipamento.getPublicId(), new ArrayList<>())) {
            pior = PrazoManutencao.pior(pior, PrazoManutencao.calcular(
                    m.getStatus(), m.getDataPrevista(), PrazoManutencao.antecedenciaDe(m), hoje));
            if (m.getDataPrevista() != null && (menor == null || m.getDataPrevista().isBefore(menor))) {
                menor = m.getDataPrevista();
            }
        }
        dto.setProximaDataPrevista(menor);
        dto.setSituacaoPrazo(pior);
        return dto;
    }

    @Transactional(readOnly = true)
    public EquipamentoResponseDTO buscarPorId(UUID id) {
        Equipamento equipamento = buscarEntidade(id);
        acessoPolicy.exigirPodeVer(equipamento.getLaboratorio());
        return comPrazo(equipamento, agendaPorEquipamento(unidadeAtual(), equipamento.getLaboratorio().getPublicId()));
    }

    /** Usado também pelo serviço de manutenções: devolve a entidade, já limitada à unidade atual. */
    @Transactional(readOnly = true)
    public Equipamento buscarEntidade(UUID id) {
        UUID unidadeId = unidadeAtual();
        return equipamentoRepository.findByPublicIdAndLaboratorioUnidadePublicId(id, unidadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipamento", id));
    }

    @Transactional
    public EquipamentoResponseDTO criar(EquipamentoRequestDTO dto) {
        UUID unidadeId = unidadeAtual();
        Laboratorio laboratorio = laboratorioRepository
                .findByPublicIdAndUnidadePublicId(dto.getLaboratorioId(), unidadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Laboratório", dto.getLaboratorioId()));

        acessoPolicy.exigirPodeGerir(laboratorio);
        // Laboratório desativado não recebe equipamento novo.
        laboratorio.validateActive();

        Equipamento equipamento = new Equipamento();
        equipamento.setLaboratorio(laboratorio);
        preencher(equipamento, dto, unidadeId, UUID.randomUUID());

        // criadoPor é opcional: se a sessão não for de um usuário desta unidade (ex.: administrador
        // geral operando outra unidade), fica nulo em vez de falhar.
        CurrentUser.find()
                .flatMap(u -> usuarioRepository.findByPublicIdAndUnidadePublicId(u.publicId(), unidadeId))
                .ifPresent(equipamento::setCriadoPor);

        return new EquipamentoResponseDTO(equipamentoRepository.save(equipamento));
    }

    @Transactional
    public EquipamentoResponseDTO atualizar(UUID id, EquipamentoRequestDTO dto) {
        UUID unidadeId = unidadeAtual();
        Equipamento equipamento = buscarEntidade(id);
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        exigirAtivo(equipamento, "editado");

        // Trocar de laboratório fica para a fase 2.
        if (dto.getLaboratorioId() != null
                && !dto.getLaboratorioId().equals(equipamento.getLaboratorio().getPublicId())) {
            throw new BusinessRuleException("Não é possível mudar o laboratório de um equipamento.");
        }

        // Na edição ignoramos o próprio equipamento na checagem de patrimônio duplicado.
        preencher(equipamento, dto, unidadeId, equipamento.getPublicId());
        return new EquipamentoResponseDTO(equipamentoRepository.save(equipamento));
    }

    @Transactional
    public EquipamentoResponseDTO baixar(UUID id, BaixaEquipamentoRequestDTO dto) {
        Equipamento equipamento = buscarEntidade(id);
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());
        exigirAtivo(equipamento, "baixado");

        if (manutencaoRepository.existsByEquipamentoIdAndStatus(equipamento.getId(), StatusManutencao.ABERTA)) {
            throw new BusinessRuleException(
                    "Conclua ou cancele a manutenção aberta antes de dar baixa no equipamento.");
        }

        // A baixa não pode ficar antes da última manutenção (não cancelada) já registrada.
        LocalDate ultimaData = manutencaoRepository
                .findByEquipamentoIdAndStatusNot(equipamento.getId(), StatusManutencao.CANCELADA).stream()
                .flatMap(m -> java.util.stream.Stream.of(m.getDataAbertura(), m.getDataConclusao()))
                .filter(java.util.Objects::nonNull)
                .max(java.util.Comparator.naturalOrder())
                .orElse(null);
        if (ultimaData != null && dto.getDataBaixa().isBefore(ultimaData)) {
            throw new BusinessRuleException("A data de baixa não pode ser anterior à última manutenção registrada.");
        }

        // Equipamento baixado não tem mais agenda: suspende os planos e cancela os agendamentos.
        planoRepository.findByEquipamentoIdAndAtivoTrue(equipamento.getId()).forEach(plano -> {
            plano.setAtivo(false);
            planoRepository.save(plano);
        });
        manutencaoRepository.findByEquipamentoIdAndStatus(equipamento.getId(), StatusManutencao.AGENDADA)
                .forEach(agendada -> {
                    agendada.setStatus(StatusManutencao.CANCELADA);
                    agendada.setMotivoCancelamento("Equipamento baixado.");
                    manutencaoRepository.save(agendada);
                });

        // As reservas futuras também deixam de valer (mesmo tratamento das manutenções agendadas).
        LocalDateTime agora = LocalDateTime.now(clock.withZone(ZoneId.of("America/Sao_Paulo")));
        List<ReservaEquipamento> reservas = reservaRepository
                .findByEquipamentoIdAndStatusAndInicioAfter(equipamento.getId(), StatusReserva.ATIVA, agora);
        if (!reservas.isEmpty()) {
            Usuario quemBaixou = CurrentUser.find()
                    .flatMap(u -> usuarioRepository.findByPublicId(u.publicId()))
                    .orElse(null);
            reservas.forEach(r -> {
                r.setStatus(StatusReserva.CANCELADA);
                r.setCanceladaPor(quemBaixou);
                r.setCanceladaEm(agora);
            });
            reservaRepository.saveAll(reservas);
        }

        equipamento.setSituacao(SituacaoEquipamento.INATIVO);
        equipamento.setDataBaixa(dto.getDataBaixa());
        equipamento.setMotivoBaixa(textoOuNulo(dto.getMotivo()));
        return new EquipamentoResponseDTO(equipamentoRepository.save(equipamento));
    }

    @Transactional
    public void excluir(UUID id) {
        Equipamento equipamento = buscarEntidade(id);
        acessoPolicy.exigirPodeGerir(equipamento.getLaboratorio());

        // Com histórico de manutenção o equipamento deve ser preservado: o caminho é a baixa.
        if (manutencaoRepository.existsByEquipamentoId(equipamento.getId())) {
            throw new BusinessRuleException(
                    "Equipamento com manutenções registradas não pode ser excluído; use a baixa.");
        }
        equipamentoRepository.delete(equipamento);
    }

    /** Copia os campos do DTO (com trim e vazio -> null) validando ano e patrimônio. */
    private void preencher(Equipamento equipamento, EquipamentoRequestDTO dto, UUID unidadeId, UUID ignorar) {
        if (dto.getAnoFabricacao() != null && dto.getAnoFabricacao() > LocalDate.now().getYear()) {
            throw new BusinessRuleException("O ano de fabricação não pode ser futuro.");
        }

        String patrimonio = textoOuNulo(dto.getPatrimonio());
        if (patrimonio != null && equipamentoRepository
                .existsByPatrimonioIgnoreCaseAndLaboratorioUnidadePublicIdAndPublicIdNot(
                        patrimonio, unidadeId, ignorar)) {
            throw new BusinessRuleException(
                    "Já existe equipamento com o patrimônio " + patrimonio + " nesta unidade.");
        }

        equipamento.setNome(textoOuNulo(dto.getNome()));
        equipamento.setMarca(textoOuNulo(dto.getMarca()));
        equipamento.setModelo(textoOuNulo(dto.getModelo()));
        equipamento.setNumeroSerie(textoOuNulo(dto.getNumeroSerie()));
        equipamento.setAnoFabricacao(dto.getAnoFabricacao());
        equipamento.setPatrimonio(patrimonio);
        equipamento.setObservacao(textoOuNulo(dto.getObservacao()));
        if (dto.getReservavel() != null) {
            equipamento.setReservavel(dto.getReservavel());
        }
    }

    private static void exigirAtivo(Equipamento equipamento, String acao) {
        if (equipamento.getSituacao() == SituacaoEquipamento.INATIVO) {
            throw new BusinessRuleException("Equipamento inativo não pode ser " + acao + ".");
        }
    }

    private static String textoOuNulo(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.trim();
        return limpo.isEmpty() ? null : limpo;
    }

    /** Exige a unidade em operação (header X-SGL-Unidade-Id) e a devolve. */
    private UUID unidadeAtual() {
        if (!TenantContext.ativo()) {
            throw new BusinessRuleException("Cabeçalho X-SGL-Unidade-Id é obrigatório para esta operação.");
        }
        return TenantContext.unidadeAtual().orElseThrow();
    }
}
