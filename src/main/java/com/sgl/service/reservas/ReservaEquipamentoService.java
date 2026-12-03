package com.sgl.service.reservas;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.dto.request.ReservaRequestDTO;
import com.sgl.dto.response.AgendaEquipamentoDTO;
import com.sgl.dto.response.AvisoManutencaoDTO;
import com.sgl.dto.response.BloqueioManutencaoDTO;
import com.sgl.dto.response.EquipamentoReservavelDTO;
import com.sgl.dto.response.ReservaResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ConflitoException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.ReservaEquipamento;
import com.sgl.model.Usuario;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.StatusReserva;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.ReservaEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.security.CurrentUser;
import com.sgl.security.PapelPolicy;
import com.sgl.tenant.TenantContext;

import lombok.RequiredArgsConstructor;

/**
 * Reserva de equipamentos: qualquer pessoa ativa da unidade reserva equipamentos marcados como
 * "Disponível para reserva", de qualquer laboratório da unidade.
 *
 * <p>Nunca duas reservas ativas no mesmo horário: a reserva trava a linha do equipamento
 * ({@link EquipamentoRepository#travarPorId}) antes de conferir sobreposição e gravar, então duas
 * pessoas clicando ao mesmo tempo viram uma fila — a segunda recebe 409.
 *
 * <p>Manutenção ABERTA com o equipamento parado bloqueia a agenda desde a abertura; manutenção
 * AGENDADA (ou aberta sem parar o equipamento) é só aviso.
 */
@Service
@RequiredArgsConstructor
public class ReservaEquipamentoService {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    static final String OCUPADO = "Este horário acabou de ser reservado. Atualize a agenda.";
    static final String PARADO = "O equipamento está parado em manutenção.";
    static final int MAXIMO_DIAS_AGENDA = 31;

    private final EquipamentoRepository equipamentoRepository;
    private final ReservaEquipamentoRepository reservaRepository;
    private final ManutencaoEquipamentoRepository manutencaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final HorarioReservas horario;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<EquipamentoReservavelDTO> listarReservaveis(UUID laboratorioId) {
        return equipamentoRepository.findReservaveis(unidadeAtual(), laboratorioId).stream()
                .map(e -> new EquipamentoReservavelDTO(e.getPublicId(), e.getNome(), e.getPatrimonio(),
                        e.getLaboratorio().getPublicId(), e.getLaboratorio().getNome()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AgendaEquipamentoDTO agenda(UUID equipamentoId, LocalDate de, LocalDate ate) {
        if (de == null || ate == null || ate.isBefore(de) || ChronoUnit.DAYS.between(de, ate) > MAXIMO_DIAS_AGENDA) {
            throw new BusinessRuleException("Consulte no máximo " + MAXIMO_DIAS_AGENDA + " dias por vez.");
        }
        Equipamento e = buscarReservavel(equipamentoId);
        List<BloqueioManutencaoDTO> bloqueios = new ArrayList<>();
        List<AvisoManutencaoDTO> avisos = new ArrayList<>();
        for (ManutencaoEquipamento m : manutencaoRepository.findByEquipamentoIdAndStatus(e.getId(), StatusManutencao.ABERTA)) {
            if (m.isEquipamentoParado() && m.getDataAbertura() != null) {
                bloqueios.add(new BloqueioManutencaoDTO(m.getDataAbertura(), null));
            } else if (m.getDataAbertura() != null) {
                avisos.add(new AvisoManutencaoDTO(m.getDataAbertura(), "Manutenção em andamento"));
            }
        }
        for (ManutencaoEquipamento m : manutencaoRepository.findByEquipamentoIdAndStatus(e.getId(), StatusManutencao.AGENDADA)) {
            if (m.getDataPrevista() != null && !m.getDataPrevista().isBefore(de) && !m.getDataPrevista().isAfter(ate)) {
                avisos.add(new AvisoManutencaoDTO(m.getDataPrevista(), "Manutenção prevista"));
            }
        }
        LocalDateTime agora = agora();
        AuthenticatedUser ator = CurrentUser.get();
        List<ReservaResponseDTO> reservas = reservaRepository
                .findAtivasNoPeriodo(e.getId(), de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
                .map(r -> paraResposta(r, ator, agora, bloqueios))
                .toList();
        return new AgendaEquipamentoDTO(e.getPublicId(), e.getNome(), e.getLaboratorio().getNome(),
                horario.turnos().stream().map(HorarioReservas.Turno::toString).toList(),
                horario.dias().stream().sorted().map(DayOfWeek::name).toList(),
                horario.diasAntecedencia(), reservas, bloqueios, avisos);
    }

    @Transactional
    public ReservaResponseDTO reservar(UUID equipamentoId, ReservaRequestDTO dto) {
        LocalDateTime agora = agora();
        horario.validar(dto.getInicio(), dto.getFim(), agora);
        Equipamento e = buscarReservavel(equipamentoId);

        // Daqui até o commit, ninguém mais reserva este equipamento: a conferência abaixo é segura.
        equipamentoRepository.travarPorId(e.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Equipamento", equipamentoId));

        LocalDate dia = dto.getInicio().toLocalDate();
        boolean parado = manutencaoRepository.findByEquipamentoIdAndStatus(e.getId(), StatusManutencao.ABERTA).stream()
                .anyMatch(m -> m.isEquipamentoParado() && m.getDataAbertura() != null && !m.getDataAbertura().isAfter(dia));
        if (parado) {
            throw new ConflitoException(PARADO);
        }
        if (reservaRepository.existsSobreposicao(e.getId(), dto.getInicio(), dto.getFim())) {
            throw new ConflitoException(OCUPADO);
        }
        ReservaEquipamento reserva = ReservaEquipamento.builder()
                .equipamento(e)
                .usuario(usuarioDaSessao())
                .inicio(dto.getInicio())
                .fim(dto.getFim())
                .observacao(textoOuNulo(dto.getObservacao()))
                .status(StatusReserva.ATIVA)
                .build();
        return paraResposta(reservaRepository.save(reserva), CurrentUser.get(), agora, List.of());
    }

    @Transactional
    public ReservaResponseDTO cancelar(UUID reservaId) {
        ReservaEquipamento r = reservaRepository
                .findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(reservaId, unidadeAtual())
                .orElseThrow(() -> new ResourceNotFoundException("Reserva", reservaId));
        AuthenticatedUser ator = CurrentUser.get();
        if (!podeGerir(r, ator)) {
            throw new AccessDeniedException("Só quem reservou, o responsável pelo laboratório ou a gestão podem cancelar.");
        }
        LocalDateTime agora = agora();
        if (r.getStatus() != StatusReserva.ATIVA || !r.getInicio().isAfter(agora)) {
            throw new BusinessRuleException("Só é possível cancelar reservas que ainda não começaram.");
        }
        r.setStatus(StatusReserva.CANCELADA);
        r.setCanceladaPor(usuarioDaSessao());
        r.setCanceladaEm(agora);
        return paraResposta(reservaRepository.save(r), ator, agora, List.of());
    }

    @Transactional(readOnly = true)
    public List<ReservaResponseDTO> minhas() {
        AuthenticatedUser ator = CurrentUser.get();
        LocalDateTime agora = agora();
        return reservaRepository
                .findByUsuarioPublicIdAndStatusAndFimAfterOrderByInicioAsc(ator.publicId(), StatusReserva.ATIVA, agora)
                .stream()
                .map(r -> paraResposta(r, ator, agora, List.of()))
                .toList();
    }

    // ---------------------------------------------------------------------

    /** Equipamento da unidade que aceita reserva; os demais "não existem" aqui (404, sem vazar). */
    private Equipamento buscarReservavel(UUID id) {
        return equipamentoRepository.findByPublicIdAndLaboratorioUnidadePublicId(id, unidadeAtual())
                .filter(e -> e.isReservavel() && e.getSituacao() != SituacaoEquipamento.INATIVO
                        && Boolean.TRUE.equals(e.getLaboratorio().getAtivo()))
                .orElseThrow(() -> new ResourceNotFoundException("Equipamento", id));
    }

    /** Dona da reserva, responsável pelo laboratório do equipamento ou gestão. */
    private static boolean podeGerir(ReservaEquipamento r, AuthenticatedUser ator) {
        return ator.publicId().equals(r.getUsuario().getPublicId())
                || PapelPolicy.isGestao(ator.papeis())
                || ator.isResponsavelPor(r.getEquipamento().getLaboratorio().getPublicId());
    }

    private static ReservaResponseDTO paraResposta(ReservaEquipamento r, AuthenticatedUser ator, LocalDateTime agora,
            List<BloqueioManutencaoDTO> bloqueios) {
        LocalDate dia = r.getInicio().toLocalDate();
        boolean conflito = bloqueios.stream().anyMatch(b -> !dia.isBefore(b.de()) && (b.ate() == null || !dia.isAfter(b.ate())));
        Equipamento e = r.getEquipamento();
        return new ReservaResponseDTO(r.getPublicId(), e.getPublicId(), e.getNome(), e.getLaboratorio().getNome(),
                r.getInicio(), r.getFim(), r.getUsuario().getNome(),
                ator.publicId().equals(r.getUsuario().getPublicId()),
                podeGerir(r, ator) && r.getInicio().isAfter(agora),
                r.getObservacao(), conflito);
    }

    private Usuario usuarioDaSessao() {
        return usuarioRepository.findByPublicId(CurrentUser.get().publicId())
                .orElseThrow(() -> new BusinessRuleException("Não foi possível identificar o usuário da sessão."));
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(clock.withZone(SAO_PAULO));
    }

    private static String textoOuNulo(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.trim();
        return limpo.isEmpty() ? null : limpo;
    }

    private static UUID unidadeAtual() {
        if (!TenantContext.ativo()) {
            throw new BusinessRuleException("Cabeçalho X-SGL-Unidade-Id é obrigatório para esta operação.");
        }
        return TenantContext.unidadeAtual().orElseThrow();
    }
}
