package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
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

import com.sgl.dto.request.BaixaEquipamentoRequestDTO;
import com.sgl.dto.request.EquipamentoRequestDTO;
import com.sgl.dto.response.EquipamentoResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.PlanoManutencaoEquipamentoRepository;
import com.sgl.model.PlanoManutencaoEquipamento;
import com.sgl.model.enums.TipoManutencao;
import java.util.List;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.tenant.TenantContext;

/**
 * Testes unitários de {@link EquipamentoService}.
 *
 * O tenant (unidade em operação) vive num ThreadLocal; por isso cada teste o define
 * com {@code TenantContext.definir(...)} e o {@code @AfterEach} sempre o limpa.
 * A política de acesso ({@link AcessoLaboratorioPolicy}) é mockada: sua regra já é
 * testada à parte.
 */
@ExtendWith(MockitoExtension.class)
class EquipamentoServiceTest {

    private static final UUID UNIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OUTRA_UNIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID LAB_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");

    @Mock
    private EquipamentoRepository equipamentoRepository;
    @Mock
    private ManutencaoEquipamentoRepository manutencaoRepository;
    @Mock
    private PlanoManutencaoEquipamentoRepository planoRepository;
    @Mock
    private LaboratorioRepository laboratorioRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private AcessoLaboratorioPolicy acessoPolicy;
    @Mock
    private com.sgl.repository.ReservaEquipamentoRepository reservaRepository;

    private EquipamentoService service;

    private Laboratorio laboratorio;
    private Equipamento equipamento;

    @BeforeEach
    void setUp() {
        TenantContext.definir(UNIDADE_ID);
        // "Hoje" fixo em 2026-11-30 para o cálculo do prazo ser previsível.
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);
        service = new EquipamentoService(equipamentoRepository, manutencaoRepository, planoRepository,
                laboratorioRepository, usuarioRepository, acessoPolicy, reservaRepository, clock);
        Unidade unidade = new Unidade();
        unidade.setPublicId(UNIDADE_ID);
        laboratorio = new Laboratorio();
        laboratorio.setPublicId(LAB_ID);
        laboratorio.setNome("Lab Química");
        laboratorio.setUnidade(unidade);
        laboratorio.setAtivo(true);

        equipamento = Equipamento.builder()
                .id(10L).publicId(EQUIP_ID).laboratorio(laboratorio).nome("Balança").build();
    }

    @AfterEach
    void limpar() {
        TenantContext.limpar();
    }

    private EquipamentoRequestDTO requestMinimo() {
        EquipamentoRequestDTO dto = new EquipamentoRequestDTO();
        dto.setLaboratorioId(LAB_ID);
        dto.setNome("  Balança  ");
        return dto;
    }

    private void laboratorioExiste() {
        when(laboratorioRepository.findByPublicIdAndUnidadePublicId(LAB_ID, UNIDADE_ID))
                .thenReturn(Optional.of(laboratorio));
    }

    private void equipamentoExiste() {
        when(equipamentoRepository.findByPublicIdAndLaboratorioUnidadePublicId(EQUIP_ID, UNIDADE_ID))
                .thenReturn(Optional.of(equipamento));
    }

    @Test
    void criaEquipamentoSoComNome() {
        laboratorioExiste();
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));

        EquipamentoResponseDTO resposta = service.criar(requestMinimo());

        ArgumentCaptor<Equipamento> captor = ArgumentCaptor.forClass(Equipamento.class);
        verify(equipamentoRepository).save(captor.capture());
        Equipamento salvo = captor.getValue();
        assertEquals("Balança", salvo.getNome());
        assertEquals(SituacaoEquipamento.EM_USO, salvo.getSituacao());
        assertNull(salvo.getMarca());
        assertNull(salvo.getModelo());
        assertNull(salvo.getNumeroSerie());
        assertNull(salvo.getAnoFabricacao());
        assertNull(salvo.getPatrimonio());
        assertNull(salvo.getObservacao());
        assertEquals("Lab Química", resposta.getLaboratorioNome());
    }

    @Test
    void rejeitaPatrimonioDuplicadoNaUnidade() {
        laboratorioExiste();
        EquipamentoRequestDTO dto = requestMinimo();
        dto.setPatrimonio("PT-001");
        when(equipamentoRepository.existsByPatrimonioIgnoreCaseAndLaboratorioUnidadePublicIdAndPublicIdNot(
                eq("PT-001"), eq(UNIDADE_ID), any(UUID.class))).thenReturn(true);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.criar(dto));

        assertEquals("Já existe equipamento com o patrimônio PT-001 nesta unidade.", ex.getMessage());
        verify(equipamentoRepository, never()).save(any());
    }

    @Test
    void rejeitaAnoFuturo() {
        laboratorioExiste();
        EquipamentoRequestDTO dto = requestMinimo();
        dto.setAnoFabricacao((short) (LocalDate.now().getYear() + 1));

        assertThrows(BusinessRuleException.class, () -> service.criar(dto));
        verify(equipamentoRepository, never()).save(any());
    }

    @Test
    void rejeitaLaboratorioInativo() {
        laboratorio.setAtivo(false);
        laboratorioExiste();

        assertThrows(BusinessRuleException.class, () -> service.criar(requestMinimo()));
        verify(equipamentoRepository, never()).save(any());
    }

    @Test
    void naoGerenteNaoCria() {
        laboratorioExiste();
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeGerir(laboratorio);

        assertThrows(AccessDeniedException.class, () -> service.criar(requestMinimo()));
        verify(equipamentoRepository, never()).save(any());
    }

    @Test
    void equipamentoDeOutraUnidadeRetorna404() {
        TenantContext.definir(OUTRA_UNIDADE_ID);
        when(equipamentoRepository.findByPublicIdAndLaboratorioUnidadePublicId(EQUIP_ID, OUTRA_UNIDADE_ID))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.buscarPorId(EQUIP_ID));
    }

    @Test
    void atualizaSemTrocarDeLaboratorio() {
        equipamentoExiste();
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));
        EquipamentoRequestDTO dto = requestMinimo();
        dto.setNome("Balança nova");
        dto.setMarca("  ");

        EquipamentoResponseDTO resposta = service.atualizar(EQUIP_ID, dto);

        assertEquals("Balança nova", resposta.getNome());
        assertNull(resposta.getMarca());
    }

    @Test
    void atualizarNaoMudaLaboratorio() {
        equipamentoExiste();
        EquipamentoRequestDTO dto = requestMinimo();
        dto.setLaboratorioId(UUID.randomUUID());

        assertThrows(BusinessRuleException.class, () -> service.atualizar(EQUIP_ID, dto));
        verify(equipamentoRepository, never()).save(any());
    }

    @Test
    void equipamentoInativoNaoEditavel() {
        equipamento.setSituacao(SituacaoEquipamento.INATIVO);
        equipamentoExiste();

        assertThrows(BusinessRuleException.class, () -> service.atualizar(EQUIP_ID, requestMinimo()));
    }

    @Test
    void baixaMarcaInativoComDataEMotivo() {
        equipamentoExiste();
        when(manutencaoRepository.existsByEquipamentoIdAndStatus(10L, StatusManutencao.ABERTA)).thenReturn(false);
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));
        BaixaEquipamentoRequestDTO dto = new BaixaEquipamentoRequestDTO();
        dto.setDataBaixa(LocalDate.now());
        dto.setMotivo("  Quebrou  ");

        EquipamentoResponseDTO resposta = service.baixar(EQUIP_ID, dto);

        assertEquals(SituacaoEquipamento.INATIVO, resposta.getSituacao());
        assertEquals(LocalDate.now(), resposta.getDataBaixa());
        assertEquals("Quebrou", resposta.getMotivoBaixa());
    }

    @Test
    void baixaAnteriorAUltimaManutencaoFalha() {
        equipamentoExiste();
        ManutencaoEquipamento concluida = ManutencaoEquipamento.builder()
                .dataAbertura(LocalDate.of(2026, 1, 5)).dataConclusao(LocalDate.of(2026, 1, 10)).build();
        when(manutencaoRepository.findByEquipamentoIdAndStatusNot(10L, StatusManutencao.CANCELADA))
                .thenReturn(java.util.List.of(concluida));
        BaixaEquipamentoRequestDTO dto = new BaixaEquipamentoRequestDTO();
        dto.setDataBaixa(LocalDate.of(2026, 1, 9));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.baixar(EQUIP_ID, dto));

        assertEquals("A data de baixa não pode ser anterior à última manutenção registrada.", ex.getMessage());
        verify(equipamentoRepository, never()).save(any());
    }

    @Test
    void baixaNoDiaDaUltimaManutencaoPassa() {
        equipamentoExiste();
        ManutencaoEquipamento concluida = ManutencaoEquipamento.builder()
                .dataAbertura(LocalDate.of(2026, 1, 5)).dataConclusao(LocalDate.of(2026, 1, 10)).build();
        when(manutencaoRepository.findByEquipamentoIdAndStatusNot(10L, StatusManutencao.CANCELADA))
                .thenReturn(java.util.List.of(concluida));
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));
        BaixaEquipamentoRequestDTO dto = new BaixaEquipamentoRequestDTO();
        dto.setDataBaixa(LocalDate.of(2026, 1, 10));

        assertEquals(SituacaoEquipamento.INATIVO, service.baixar(EQUIP_ID, dto).getSituacao());
    }

    @Test
    void atualizarPassaOPropriPublicIdComoIgnorado() {
        equipamentoExiste();
        equipamento.setPatrimonio("PT-001");
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));
        // Só "existe outro" se o UUID ignorado NÃO for o do próprio equipamento.
        when(equipamentoRepository.existsByPatrimonioIgnoreCaseAndLaboratorioUnidadePublicIdAndPublicIdNot(
                eq("PT-001"), eq(UNIDADE_ID), eq(EQUIP_ID))).thenReturn(false);
        EquipamentoRequestDTO dto = requestMinimo();
        dto.setPatrimonio("PT-001");

        EquipamentoResponseDTO resposta = service.atualizar(EQUIP_ID, dto);

        assertEquals("PT-001", resposta.getPatrimonio());
        verify(equipamentoRepository).existsByPatrimonioIgnoreCaseAndLaboratorioUnidadePublicIdAndPublicIdNot(
                "PT-001", UNIDADE_ID, EQUIP_ID);
    }

    @Test
    void baixaComManutencaoAbertaFalha() {
        equipamentoExiste();
        when(manutencaoRepository.existsByEquipamentoIdAndStatus(10L, StatusManutencao.ABERTA)).thenReturn(true);
        BaixaEquipamentoRequestDTO dto = new BaixaEquipamentoRequestDTO();
        dto.setDataBaixa(LocalDate.now());
        dto.setMotivo("Quebrou");

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.baixar(EQUIP_ID, dto));

        assertEquals("Conclua ou cancele a manutenção aberta antes de dar baixa no equipamento.", ex.getMessage());
        verify(equipamentoRepository, never()).save(any());
    }

    @Test
    void excluiSemHistorico() {
        equipamentoExiste();
        when(manutencaoRepository.existsByEquipamentoId(10L)).thenReturn(false);

        service.excluir(EQUIP_ID);

        verify(equipamentoRepository).delete(equipamento);
    }

    @Test
    void naoExcluiComHistorico() {
        equipamentoExiste();
        when(manutencaoRepository.existsByEquipamentoId(anyLong())).thenReturn(true);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.excluir(EQUIP_ID));

        assertEquals("Equipamento com manutenções registradas não pode ser excluído; use a baixa.", ex.getMessage());
        verify(equipamentoRepository, never()).delete(any(Equipamento.class));
    }

    @Test
    void baixaDesativaPlanosECancelaAgendadas() {
        equipamentoExiste();
        when(manutencaoRepository.existsByEquipamentoIdAndStatus(10L, StatusManutencao.ABERTA)).thenReturn(false);
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));
        PlanoManutencaoEquipamento plano = PlanoManutencaoEquipamento.builder()
                .id(30L).equipamento(equipamento).tipo(TipoManutencao.CALIBRACAO)
                .periodicidadeMeses((short) 12).ativo(true).build();
        ManutencaoEquipamento agendada = ManutencaoEquipamento.builder()
                .status(StatusManutencao.AGENDADA).dataPrevista(LocalDate.of(2027, 1, 1)).build();
        when(planoRepository.findByEquipamentoIdAndAtivoTrue(10L)).thenReturn(List.of(plano));
        when(manutencaoRepository.findByEquipamentoIdAndStatus(10L, StatusManutencao.AGENDADA))
                .thenReturn(List.of(agendada));
        BaixaEquipamentoRequestDTO dto = new BaixaEquipamentoRequestDTO();
        dto.setDataBaixa(LocalDate.now());
        dto.setMotivo("Obsoleto");

        service.baixar(EQUIP_ID, dto);

        assertEquals(false, plano.isAtivo());
        assertEquals(StatusManutencao.CANCELADA, agendada.getStatus());
        assertEquals("Equipamento baixado.", agendada.getMotivoCancelamento());
        verify(planoRepository).save(plano);
        verify(manutencaoRepository).save(agendada);
    }

    private ManutencaoEquipamento pendente(Equipamento e, String data, StatusManutencao status) {
        return ManutencaoEquipamento.builder().id(30L).publicId(UUID.randomUUID()).equipamento(e)
                .laboratorio(laboratorio).tipo(TipoManutencao.PREVENTIVA).status(status)
                .dataPrevista(LocalDate.parse(data)).build();
    }

    @Test
    void listarPorLaboratorioTrazProximaDataESituacao() {
        when(equipamentoRepository.findByLaboratorioPublicIdAndLaboratorioUnidadePublicIdOrderByNomeAsc(
                LAB_ID, UNIDADE_ID)).thenReturn(List.of(equipamento));
        // Dois pendentes: um atrasado (29/11) e um distante. Vale a menor data e a pior situação.
        when(manutencaoRepository.findAgendaPendente(UNIDADE_ID, LAB_ID,
                List.of(StatusManutencao.AGENDADA, StatusManutencao.ABERTA)))
                .thenReturn(List.of(pendente(equipamento, "2026-11-29", StatusManutencao.AGENDADA),
                        pendente(equipamento, "2027-06-01", StatusManutencao.AGENDADA)));

        EquipamentoResponseDTO r = service.listarPorLaboratorio(LAB_ID).get(0);

        assertEquals(LocalDate.parse("2026-11-29"), r.getProximaDataPrevista());
        assertEquals(com.sgl.model.enums.SituacaoPrazo.ATRASADA, r.getSituacaoPrazo());
    }

    @Test
    void listarPorLaboratorioFazUmaUnicaConsultaDaAgenda() {
        Equipamento outro = Equipamento.builder().id(11L).publicId(UUID.randomUUID())
                .laboratorio(laboratorio).nome("Centrífuga").build();
        when(equipamentoRepository.findByLaboratorioPublicIdAndLaboratorioUnidadePublicIdOrderByNomeAsc(
                LAB_ID, UNIDADE_ID)).thenReturn(List.of(equipamento, outro));

        service.listarPorLaboratorio(LAB_ID);

        verify(manutencaoRepository, times(1)).findAgendaPendente(eq(UNIDADE_ID), eq(LAB_ID), any());
    }

    // Leitura restrita: quem não pode ver o laboratório recebe 403 e nada é consultado.
    @Test
    void quemNaoVeOLaboratorioNaoListaSeusEquipamentos() {
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeVer(LAB_ID);

        assertThrows(AccessDeniedException.class, () -> service.listarPorLaboratorio(LAB_ID));
        verify(equipamentoRepository, never())
                .findByLaboratorioPublicIdAndLaboratorioUnidadePublicIdOrderByNomeAsc(any(), any());
    }

    @Test
    void quemNaoVeOLaboratorioNaoAbreAFicha() {
        equipamentoExiste();
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeVer(laboratorio);

        assertThrows(AccessDeniedException.class, () -> service.buscarPorId(EQUIP_ID));
    }

    // ---- Reserva de equipamentos ----

    @Test
    void atualizarLigaReservavel() {
        equipamentoExiste();
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));
        EquipamentoRequestDTO dto = requestMinimo();
        dto.setReservavel(true);

        EquipamentoResponseDTO resposta = service.atualizar(EQUIP_ID, dto);

        assertEquals(true, equipamento.isReservavel());
        assertEquals(true, resposta.isReservavel());
    }

    @Test
    void criarSemInformarFicaNaoReservavel() {
        laboratorioExiste();
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));

        EquipamentoResponseDTO resposta = service.criar(requestMinimo());

        assertEquals(false, resposta.isReservavel());
    }

    @Test
    void baixaCancelaReservasFuturas() {
        equipamentoExiste();
        when(manutencaoRepository.existsByEquipamentoIdAndStatus(10L, StatusManutencao.ABERTA)).thenReturn(false);
        when(equipamentoRepository.save(any(Equipamento.class))).thenAnswer(i -> i.getArgument(0));
        com.sgl.model.ReservaEquipamento r1 = com.sgl.model.ReservaEquipamento.builder()
                .status(com.sgl.model.enums.StatusReserva.ATIVA).build();
        com.sgl.model.ReservaEquipamento r2 = com.sgl.model.ReservaEquipamento.builder()
                .status(com.sgl.model.enums.StatusReserva.ATIVA).build();
        when(reservaRepository.findByEquipamentoIdAndStatusAndInicioAfter(eq(10L),
                eq(com.sgl.model.enums.StatusReserva.ATIVA), any())).thenReturn(List.of(r1, r2));
        BaixaEquipamentoRequestDTO dto = new BaixaEquipamentoRequestDTO();
        dto.setDataBaixa(LocalDate.now());
        dto.setMotivo("Obsoleto");

        service.baixar(EQUIP_ID, dto);

        assertEquals(com.sgl.model.enums.StatusReserva.CANCELADA, r1.getStatus());
        assertEquals(com.sgl.model.enums.StatusReserva.CANCELADA, r2.getStatus());
        assertNotNull(r1.getCanceladaEm());
        verify(reservaRepository).saveAll(List.of(r1, r2));
    }
}
