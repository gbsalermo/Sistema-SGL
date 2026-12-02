package com.sgl.service.reservas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sgl.dto.request.ReservaRequestDTO;
import com.sgl.dto.response.AgendaEquipamentoDTO;
import com.sgl.dto.response.ReservaResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ConflitoException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.ReservaEquipamento;
import com.sgl.model.Usuario;
import com.sgl.model.enums.CategoriaCargo;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.StatusReserva;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.ReservaEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.tenant.TenantContext;

/**
 * Regras da reserva de equipamentos. "Agora" fixo: quarta-feira, 02/12/2026, 09:00 em São Paulo
 * (12:00 UTC). Reservas de teste na quinta, 03/12.
 */
@ExtendWith(MockitoExtension.class)
class ReservaEquipamentoServiceTest {

    private static final UUID UNIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID EU = UUID.fromString("00000000-0000-0000-0000-0000000000aa");

    @Mock private EquipamentoRepository equipamentoRepository;
    @Mock private ReservaEquipamentoRepository reservaRepository;
    @Mock private ManutencaoEquipamentoRepository manutencaoRepository;
    @Mock private UsuarioRepository usuarioRepository;

    private ReservaEquipamentoService service;
    private Laboratorio laboratorio;
    private Equipamento equipamento;
    private Usuario eu;

    @BeforeEach
    void setUp() {
        TenantContext.definir(UNIDADE_ID);
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC);
        service = new ReservaEquipamentoService(equipamentoRepository, reservaRepository, manutencaoRepository,
                usuarioRepository, new HorarioReservas("07:30-12:00,13:30-17:00", "MON-FRI", 30), clock);
        laboratorio = new Laboratorio();
        laboratorio.setPublicId(UUID.randomUUID());
        laboratorio.setNome("Lab Química");
        laboratorio.setAtivo(true);
        equipamento = Equipamento.builder().id(10L).publicId(EQUIP_ID).laboratorio(laboratorio)
                .nome("Espectrofotômetro").situacao(SituacaoEquipamento.EM_USO).reservavel(true).build();
        eu = new Usuario();
        eu.setPublicId(EU);
        eu.setNome("Ana");
        autenticar(Set.of(), Set.of());
    }

    @AfterEach
    void limpar() {
        TenantContext.limpar();
        SecurityContextHolder.clearContext();
    }

    /** Sessão de "Ana" (EU) com os papéis e laboratórios de responsável indicados. */
    private void autenticar(Set<PapelSistema> papeis, Set<UUID> responsavelPor) {
        AuthenticatedUser u = new AuthenticatedUser(EU, papeis, CategoriaCargo.TECNICO, responsavelPor,
                SituacaoUsuario.ATIVO, UNIDADE_ID);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(u, null, List.of()));
    }

    private static LocalDateTime t(String hora) {
        return LocalDateTime.parse("2026-12-03T" + hora);
    }

    private static ReservaRequestDTO pedido(String inicio, String fim) {
        ReservaRequestDTO dto = new ReservaRequestDTO();
        dto.setInicio(t(inicio));
        dto.setFim(t(fim));
        return dto;
    }

    private void equipamentoEncontrado() {
        when(equipamentoRepository.findByPublicIdAndLaboratorioUnidadePublicId(EQUIP_ID, UNIDADE_ID))
                .thenReturn(Optional.of(equipamento));
    }

    private void prontoParaReservar() {
        equipamentoEncontrado();
        when(equipamentoRepository.travarPorId(10L)).thenReturn(Optional.of(equipamento));
        // lenient: nos testes de recusa o serviço para antes de buscar quem está reservando.
        org.mockito.Mockito.lenient().when(usuarioRepository.findByPublicId(EU)).thenReturn(Optional.of(eu));
    }

    private ReservaEquipamento reservaDe(Usuario dono, String inicio, String fim) {
        return ReservaEquipamento.builder().id(50L).publicId(UUID.randomUUID()).equipamento(equipamento)
                .usuario(dono).inicio(t(inicio)).fim(t(fim)).status(StatusReserva.ATIVA).build();
    }

    private ManutencaoEquipamento manutencao(StatusManutencao status, boolean parado, LocalDate abertura, LocalDate prevista) {
        return ManutencaoEquipamento.builder().equipamento(equipamento).tipo(TipoManutencao.CALIBRACAO)
                .status(status).equipamentoParado(parado).dataAbertura(abertura).dataPrevista(prevista).build();
    }

    @Test
    void reservaHorarioLivre() {
        prontoParaReservar();
        when(reservaRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ReservaResponseDTO r = service.reservar(EQUIP_ID, pedido("08:00", "09:00"));

        assertEquals(t("08:00"), r.inicio());
        assertTrue(r.minha());
        verify(equipamentoRepository).travarPorId(10L); // a trava vem antes da conferência
    }

    @Test
    void recusaSobreposicaoCom409() {
        prontoParaReservar();
        when(reservaRepository.existsSobreposicao(10L, t("08:00"), t("09:00"))).thenReturn(true);

        ConflitoException erro = assertThrows(ConflitoException.class, () -> service.reservar(EQUIP_ID, pedido("08:00", "09:00")));
        assertEquals("Este horário acabou de ser reservado. Atualize a agenda.", erro.getMessage());
        verify(reservaRepository, never()).save(any());
    }

    @Test
    void permiteReservaQueEncosta() {
        prontoParaReservar();
        // O repositório real trata "encostada" como livre (ver ReservaEquipamentoRepositoryTest).
        when(reservaRepository.existsSobreposicao(10L, t("10:00"), t("10:30"))).thenReturn(false);
        when(reservaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals(t("10:30"), service.reservar(EQUIP_ID, pedido("10:00", "10:30")).fim());
    }

    @Test
    void recusaAtravessandoReservaNoAlmoco() {
        prontoParaReservar();
        when(reservaRepository.existsSobreposicao(10L, t("13:30"), t("14:00"))).thenReturn(true);
        assertThrows(ConflitoException.class, () -> service.reservar(EQUIP_ID, pedido("13:30", "14:00")));
    }

    @Test
    void manutencaoParadaBloqueia() {
        prontoParaReservar();
        when(manutencaoRepository.findByEquipamentoIdAndStatus(10L, StatusManutencao.ABERTA))
                .thenReturn(List.of(manutencao(StatusManutencao.ABERTA, true, LocalDate.of(2026, 12, 1), null)));

        ConflitoException erro = assertThrows(ConflitoException.class, () -> service.reservar(EQUIP_ID, pedido("08:00", "08:30")));
        assertEquals("O equipamento está parado em manutenção.", erro.getMessage());
    }

    @Test
    void manutencaoAgendadaSoAvisa() {
        prontoParaReservar();
        when(reservaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        service.reservar(EQUIP_ID, pedido("08:00", "08:30")); // não lança

        when(manutencaoRepository.findByEquipamentoIdAndStatus(10L, StatusManutencao.ABERTA)).thenReturn(List.of());
        when(manutencaoRepository.findByEquipamentoIdAndStatus(10L, StatusManutencao.AGENDADA))
                .thenReturn(List.of(manutencao(StatusManutencao.AGENDADA, false, null, LocalDate.of(2026, 12, 3))));
        AgendaEquipamentoDTO agenda = service.agenda(EQUIP_ID, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 4));
        assertEquals(1, agenda.avisos().size());
        assertEquals(LocalDate.of(2026, 12, 3), agenda.avisos().get(0).data());
        assertTrue(agenda.bloqueios().isEmpty());
    }

    @Test
    void naoReservavelDa404() {
        equipamento.setReservavel(false);
        equipamentoEncontrado();
        assertThrows(ResourceNotFoundException.class, () -> service.agenda(EQUIP_ID, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 4)));
        assertThrows(ResourceNotFoundException.class, () -> service.reservar(EQUIP_ID, pedido("08:00", "08:30")));
    }

    @Test
    void inativoDa404() {
        equipamento.setSituacao(SituacaoEquipamento.INATIVO);
        equipamentoEncontrado();
        assertThrows(ResourceNotFoundException.class, () -> service.reservar(EQUIP_ID, pedido("08:00", "08:30")));
    }

    @Test
    void qualquerUsuarioDaUnidadeReservaMesmoSemSerDoLaboratorio() {
        autenticar(Set.of(), Set.of(UUID.randomUUID())); // responsável por OUTRO laboratório
        prontoParaReservar();
        when(reservaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals("Espectrofotômetro", service.reservar(EQUIP_ID, pedido("08:00", "08:30")).equipamentoNome());
    }

    @Test
    void horarioInvalidoNaoTravaNemGrava() {
        assertThrows(BusinessRuleException.class, () -> service.reservar(EQUIP_ID, pedido("12:00", "13:30")));
        verify(equipamentoRepository, never()).travarPorId(any());
    }

    private void reservaEncontrada(ReservaEquipamento r) {
        when(reservaRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(r.getPublicId(), UNIDADE_ID))
                .thenReturn(Optional.of(r));
    }

    @Test
    void donoCancelaAntesDoInicio() {
        ReservaEquipamento r = reservaDe(eu, "08:00", "09:00");
        reservaEncontrada(r);
        when(usuarioRepository.findByPublicId(EU)).thenReturn(Optional.of(eu));
        when(reservaRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.cancelar(r.getPublicId());

        assertEquals(StatusReserva.CANCELADA, r.getStatus());
        assertEquals(eu, r.getCanceladaPor());
    }

    @Test
    void outroUsuarioNaoCancela() {
        Usuario outro = new Usuario();
        outro.setPublicId(UUID.randomUUID());
        ReservaEquipamento r = reservaDe(outro, "08:00", "09:00");
        reservaEncontrada(r);
        assertThrows(AccessDeniedException.class, () -> service.cancelar(r.getPublicId()));
        assertEquals(StatusReserva.ATIVA, r.getStatus());
    }

    @Test
    void responsavelCancelaReservaDeOutro() {
        autenticar(Set.of(), Set.of(laboratorio.getPublicId()));
        Usuario outro = new Usuario();
        outro.setPublicId(UUID.randomUUID());
        ReservaEquipamento r = reservaDe(outro, "08:00", "09:00");
        reservaEncontrada(r);
        when(usuarioRepository.findByPublicId(EU)).thenReturn(Optional.of(eu));
        when(reservaRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.cancelar(r.getPublicId());
        assertEquals(StatusReserva.CANCELADA, r.getStatus());
    }

    @Test
    void gestaoCancelaReservaDeOutro() {
        autenticar(Set.of(PapelSistema.GESTOR), Set.of());
        Usuario outro = new Usuario();
        outro.setPublicId(UUID.randomUUID());
        ReservaEquipamento r = reservaDe(outro, "08:00", "09:00");
        reservaEncontrada(r);
        when(usuarioRepository.findByPublicId(EU)).thenReturn(Optional.of(eu));
        when(reservaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        service.cancelar(r.getPublicId());
        assertEquals(StatusReserva.CANCELADA, r.getStatus());
    }

    @Test
    void naoCancelaReservaQueJaComecou() {
        ReservaEquipamento r = ReservaEquipamento.builder().publicId(UUID.randomUUID()).equipamento(equipamento).usuario(eu)
                .inicio(LocalDateTime.parse("2026-12-02T08:30")).fim(LocalDateTime.parse("2026-12-02T10:00"))
                .status(StatusReserva.ATIVA).build();
        reservaEncontrada(r);
        BusinessRuleException erro = assertThrows(BusinessRuleException.class, () -> service.cancelar(r.getPublicId()));
        assertEquals("Só é possível cancelar reservas que ainda não começaram.", erro.getMessage());
    }

    @Test
    void agendaMarcaConflitoComManutencaoEQuemPodeCancelar() {
        equipamentoEncontrado();
        Usuario outro = new Usuario();
        outro.setPublicId(UUID.randomUUID());
        outro.setNome("Bruno");
        ReservaEquipamento minha = reservaDe(eu, "08:00", "09:00");
        ReservaEquipamento dele = reservaDe(outro, "10:00", "11:00");
        when(reservaRepository.findAtivasNoPeriodo(eq(10L), any(), any())).thenReturn(List.of(minha, dele));
        when(manutencaoRepository.findByEquipamentoIdAndStatus(10L, StatusManutencao.ABERTA))
                .thenReturn(List.of(manutencao(StatusManutencao.ABERTA, true, LocalDate.of(2026, 12, 3), null)));

        AgendaEquipamentoDTO agenda = service.agenda(EQUIP_ID, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 4));

        assertEquals(List.of("07:30-12:00", "13:30-17:00"), agenda.turnos());
        assertEquals(1, agenda.bloqueios().size());
        assertTrue(agenda.reservas().get(0).conflitaComManutencao());
        assertTrue(agenda.reservas().get(0).podeCancelar());
        assertFalse(agenda.reservas().get(1).podeCancelar());
        assertEquals("Bruno", agenda.reservas().get(1).usuarioNome());
    }

    @Test
    void agendaRecusaPeriodoMaiorQue31Dias() {
        BusinessRuleException erro = assertThrows(BusinessRuleException.class,
                () -> service.agenda(EQUIP_ID, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 15)));
        assertEquals("Consulte no máximo 31 dias por vez.", erro.getMessage());
    }
}
