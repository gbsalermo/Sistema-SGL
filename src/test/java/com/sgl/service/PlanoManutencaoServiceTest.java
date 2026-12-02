package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sgl.dto.request.PlanoManutencaoRequestDTO;
import com.sgl.dto.request.ReativacaoPlanoRequestDTO;
import com.sgl.dto.response.PlanoManutencaoResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.PlanoManutencaoEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.PlanoManutencaoEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.tenant.TenantContext;

/**
 * Testes unitários de {@link PlanoManutencaoService}. Repositórios mockados; tenant e usuário
 * da sessão ficam em ThreadLocals, então o setUp os define e o @AfterEach os limpa.
 */
@ExtendWith(MockitoExtension.class)
class PlanoManutencaoServiceTest {

    private static final UUID UNIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID LAB_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID PLANO_ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final UUID USUARIO_ID = UUID.fromString("00000000-0000-0000-0000-000000000006");

    @Mock
    private PlanoManutencaoEquipamentoRepository planoRepository;
    @Mock
    private ManutencaoEquipamentoRepository manutencaoRepository;
    @Mock
    private EquipamentoService equipamentoService;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private AcessoLaboratorioPolicy acessoPolicy;

    @InjectMocks
    private PlanoManutencaoService service;

    private Laboratorio laboratorio;
    private Equipamento equipamento;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        TenantContext.definir(UNIDADE_ID);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(USUARIO_ID, Set.of(PapelSistema.GESTOR), null, Set.of(),
                        SituacaoUsuario.ATIVO, UNIDADE_ID),
                null, List.of()));

        Unidade unidade = new Unidade();
        unidade.setPublicId(UNIDADE_ID);
        laboratorio = new Laboratorio();
        laboratorio.setPublicId(LAB_ID);
        laboratorio.setUnidade(unidade);
        equipamento = Equipamento.builder()
                .id(10L).publicId(EQUIP_ID).laboratorio(laboratorio).nome("Balança").build();
        usuario = new Usuario();
        usuario.setPublicId(USUARIO_ID);
    }

    @AfterEach
    void limpar() {
        TenantContext.limpar();
        SecurityContextHolder.clearContext();
    }

    // ---------- auxiliares ----------

    private PlanoManutencaoRequestDTO request(TipoManutencao tipo, LocalDate primeira) {
        PlanoManutencaoRequestDTO dto = new PlanoManutencaoRequestDTO();
        dto.setTipo(tipo);
        dto.setPeriodicidadeMeses((short) 12);
        dto.setDescricao("  Calibração anual  ");
        dto.setPrimeiraDataPrevista(primeira);
        return dto;
    }

    private PlanoManutencaoEquipamento plano(boolean ativo) {
        return PlanoManutencaoEquipamento.builder()
                .id(20L).publicId(PLANO_ID).equipamento(equipamento)
                .tipo(TipoManutencao.CALIBRACAO).periodicidadeMeses((short) 6)
                .antecedenciaAvisoDias((short) 15).ativo(ativo).build();
    }

    private void equipamentoEncontrado() {
        when(equipamentoService.buscarEntidade(EQUIP_ID)).thenReturn(equipamento);
    }

    private void usuarioEncontrado() {
        when(usuarioRepository.findByPublicId(USUARIO_ID)).thenReturn(Optional.of(usuario));
    }

    private void planoEncontrado(PlanoManutencaoEquipamento p) {
        when(planoRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(PLANO_ID, UNIDADE_ID))
                .thenReturn(Optional.of(p));
    }

    private void saveDevolveArgumento() {
        when(planoRepository.saveAndFlush(any(PlanoManutencaoEquipamento.class)))
                .thenAnswer(i -> i.getArgument(0));
        when(manutencaoRepository.saveAndFlush(any(ManutencaoEquipamento.class)))
                .thenAnswer(i -> i.getArgument(0));
    }

    private ManutencaoEquipamento agendada(LocalDate data) {
        return ManutencaoEquipamento.builder().status(StatusManutencao.AGENDADA)
                .tipo(TipoManutencao.CALIBRACAO).dataPrevista(data).build();
    }

    // ---------- criar ----------

    @Test
    void criarGeraPrimeiraAgendada() {
        equipamentoEncontrado();
        usuarioEncontrado();
        saveDevolveArgumento();
        LocalDate primeira = LocalDate.now().plusDays(20);

        PlanoManutencaoResponseDTO resposta = service.criar(EQUIP_ID, request(TipoManutencao.CALIBRACAO, primeira));

        ArgumentCaptor<PlanoManutencaoEquipamento> planoCap = ArgumentCaptor.forClass(PlanoManutencaoEquipamento.class);
        verify(planoRepository).saveAndFlush(planoCap.capture());
        assertEquals("Calibração anual", planoCap.getValue().getDescricao());
        assertEquals(TipoManutencao.CALIBRACAO, planoCap.getValue().getTipo());
        assertEquals(true, planoCap.getValue().isAtivo());

        ArgumentCaptor<ManutencaoEquipamento> manCap = ArgumentCaptor.forClass(ManutencaoEquipamento.class);
        verify(manutencaoRepository).saveAndFlush(manCap.capture());
        ManutencaoEquipamento m = manCap.getValue();
        assertEquals(StatusManutencao.AGENDADA, m.getStatus());
        assertSame(planoCap.getValue(), m.getPlano());
        assertEquals(primeira, m.getDataPrevista());
        assertEquals(TipoManutencao.CALIBRACAO, m.getTipo());
        assertSame(laboratorio, m.getLaboratorio());
        assertSame(usuario, m.getRegistradoPor());
        assertEquals(false, m.isEquipamentoParado());
        assertEquals(primeira, resposta.getProximaDataPrevista());
        verify(acessoPolicy).exigirPodeGerir(laboratorio);
    }

    @Test
    void criarSemPrimeiraDataFalha() {
        equipamentoEncontrado();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.criar(EQUIP_ID, request(TipoManutencao.PREVENTIVA, null)));

        assertEquals("Informe a data prevista da primeira manutenção do plano.", ex.getMessage());
        verify(planoRepository, never()).saveAndFlush(any());
    }

    @Test
    void planoCorretivoFalha() {
        equipamentoEncontrado();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.criar(EQUIP_ID, request(TipoManutencao.CORRETIVA, LocalDate.now())));

        assertEquals("Plano de manutenção não pode ser do tipo corretiva.", ex.getMessage());
        verify(planoRepository, never()).saveAndFlush(any());
    }

    @Test
    void equipamentoInativoNaoRecebePlano() {
        equipamento.setSituacao(SituacaoEquipamento.INATIVO);
        equipamentoEncontrado();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.criar(EQUIP_ID, request(TipoManutencao.PREVENTIVA, LocalDate.now())));

        assertEquals("Equipamento baixado não pode receber plano de manutenção.", ex.getMessage());
        verify(planoRepository, never()).saveAndFlush(any());
    }

    @Test
    void antecedenciaNulaViraTrinta() {
        equipamentoEncontrado();
        usuarioEncontrado();
        saveDevolveArgumento();

        PlanoManutencaoResponseDTO resposta = service.criar(EQUIP_ID,
                request(TipoManutencao.VERIFICACAO, LocalDate.now()));

        assertEquals((short) 30, resposta.getAntecedenciaAvisoDias());
    }

    @Test
    void naoGerenteNaoCriaPlano() {
        equipamentoEncontrado();
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeGerir(laboratorio);

        assertThrows(AccessDeniedException.class,
                () -> service.criar(EQUIP_ID, request(TipoManutencao.PREVENTIVA, LocalDate.now())));

        verify(planoRepository, never()).saveAndFlush(any());
        verify(manutencaoRepository, never()).saveAndFlush(any());
    }

    // ---------- atualizar ----------

    @Test
    void atualizarNaoMoveAgendada() {
        PlanoManutencaoEquipamento p = plano(true);
        planoEncontrado(p);
        LocalDate dataOriginal = LocalDate.now().plusDays(10);
        ManutencaoEquipamento ag = agendada(dataOriginal);
        when(manutencaoRepository.findFirstByPlanoIdAndStatus(20L, StatusManutencao.AGENDADA))
                .thenReturn(Optional.of(ag));
        when(planoRepository.saveAndFlush(any(PlanoManutencaoEquipamento.class)))
                .thenAnswer(i -> i.getArgument(0));
        PlanoManutencaoRequestDTO dto = request(TipoManutencao.PREVENTIVA, LocalDate.now().plusDays(99));
        dto.setPeriodicidadeMeses((short) 24);
        dto.setAntecedenciaAvisoDias((short) 45);

        PlanoManutencaoResponseDTO resposta = service.atualizar(PLANO_ID, dto);

        assertEquals((short) 24, p.getPeriodicidadeMeses());
        assertEquals((short) 45, p.getAntecedenciaAvisoDias());
        // O tipo não muda e a agendada continua na data original.
        assertEquals(TipoManutencao.CALIBRACAO, p.getTipo());
        assertEquals(dataOriginal, ag.getDataPrevista());
        assertEquals(dataOriginal, resposta.getProximaDataPrevista());
        verify(manutencaoRepository, never()).saveAndFlush(any());
    }

    // ---------- desativar / reativar ----------

    @Test
    void desativarCancelaAgendada() {
        PlanoManutencaoEquipamento p = plano(true);
        planoEncontrado(p);
        ManutencaoEquipamento ag = agendada(LocalDate.now().plusDays(10));
        when(manutencaoRepository.findFirstByPlanoIdAndStatus(20L, StatusManutencao.AGENDADA))
                .thenReturn(Optional.of(ag)).thenReturn(Optional.empty());
        saveDevolveArgumento();

        PlanoManutencaoResponseDTO resposta = service.desativar(PLANO_ID);

        assertEquals(false, p.isAtivo());
        assertEquals(StatusManutencao.CANCELADA, ag.getStatus());
        assertEquals("Plano de manutenção suspenso.", ag.getMotivoCancelamento());
        assertEquals(false, resposta.isAtivo());
        verify(acessoPolicy).exigirPodeGerir(laboratorio);
    }

    @Test
    void reativarGeraAgendadaNaData() {
        PlanoManutencaoEquipamento p = plano(false);
        planoEncontrado(p);
        usuarioEncontrado();
        saveDevolveArgumento();
        when(manutencaoRepository.existsByPlanoIdAndStatus(20L, StatusManutencao.AGENDADA)).thenReturn(false);
        LocalDate data = LocalDate.now().plusDays(40);
        ReativacaoPlanoRequestDTO dto = new ReativacaoPlanoRequestDTO();
        dto.setProximaDataPrevista(data);

        PlanoManutencaoResponseDTO resposta = service.reativar(PLANO_ID, dto);

        assertEquals(true, p.isAtivo());
        ArgumentCaptor<ManutencaoEquipamento> cap = ArgumentCaptor.forClass(ManutencaoEquipamento.class);
        verify(manutencaoRepository).saveAndFlush(cap.capture());
        assertEquals(StatusManutencao.AGENDADA, cap.getValue().getStatus());
        assertEquals(data, cap.getValue().getDataPrevista());
        assertSame(p, cap.getValue().getPlano());
        assertEquals(data, resposta.getProximaDataPrevista());
    }

    @Test
    void reativarComAgendadaExistenteFalha() {
        planoEncontrado(plano(false));
        when(manutencaoRepository.existsByPlanoIdAndStatus(20L, StatusManutencao.AGENDADA)).thenReturn(true);
        ReativacaoPlanoRequestDTO dto = new ReativacaoPlanoRequestDTO();
        dto.setProximaDataPrevista(LocalDate.now().plusDays(5));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.reativar(PLANO_ID, dto));

        assertEquals("O plano já tem uma manutenção agendada.", ex.getMessage());
        verify(manutencaoRepository, never()).saveAndFlush(any());
    }

    // ---------- sem permissão de gerir ----------

    @Test
    void semPermissaoNaoAtualizaNemSuspendeNemReativa() {
        PlanoManutencaoEquipamento p = plano(true);
        planoEncontrado(p);
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeGerir(laboratorio);
        PlanoManutencaoRequestDTO dto = request(TipoManutencao.PREVENTIVA, LocalDate.now().plusDays(5));
        ReativacaoPlanoRequestDTO reativacao = new ReativacaoPlanoRequestDTO();
        reativacao.setProximaDataPrevista(LocalDate.now().plusDays(5));

        assertThrows(AccessDeniedException.class, () -> service.atualizar(PLANO_ID, dto));
        assertThrows(AccessDeniedException.class, () -> service.desativar(PLANO_ID));
        assertThrows(AccessDeniedException.class, () -> service.reativar(PLANO_ID, reativacao));

        // Nada foi gravado e o plano continua como estava.
        assertEquals(true, p.isAtivo());
        verify(planoRepository, never()).saveAndFlush(any());
        verify(manutencaoRepository, never()).saveAndFlush(any());
        verify(manutencaoRepository, never()).save(any());
    }

    // ---------- tenant ----------

    @Test
    void planoDeOutraUnidadeRetorna404() {
        when(planoRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(PLANO_ID, UNIDADE_ID))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.desativar(PLANO_ID));
        verify(acessoPolicy, never()).exigirPodeGerir(any());
    }

    // Os planos seguem a regra de leitura da ficha: sem acesso ao laboratório, 403 e nada é consultado.
    @Test
    void quemNaoVeOLaboratorioNaoListaOsPlanos() {
        equipamentoEncontrado();
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeVer(laboratorio);

        assertThrows(AccessDeniedException.class, () -> service.listar(EQUIP_ID));
        verify(planoRepository, never()).findByEquipamentoIdOrderByTipoAscCriadoEmAsc(anyLong());
    }
}
