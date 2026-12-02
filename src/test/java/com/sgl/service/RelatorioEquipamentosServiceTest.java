package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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

import com.sgl.dto.response.GrupoRelatorioManutencaoDTO;
import com.sgl.dto.response.ItemRelatorioEquipamentoDTO;
import com.sgl.dto.response.RelatorioEquipamentosResponseDTO;
import com.sgl.dto.response.RelatorioManutencoesResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.enums.AgrupamentoRelatorioManutencao;
import com.sgl.model.enums.CategoriaCargo;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.tenant.TenantContext;

/**
 * Testes de {@link RelatorioEquipamentosService}: quem pode gerar, filtros, agrupamento e totais.
 *
 * "Hoje" é fixo em 02/12/2026 (meio-dia UTC = 09h em São Paulo) para as contas de prazo e de
 * dias parado serem previsíveis. A política de acesso é mockada: sua regra é testada à parte.
 */
@ExtendWith(MockitoExtension.class)
class RelatorioEquipamentosServiceTest {

    private static final UUID UNIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID LAB_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");

    @Mock
    private EquipamentoRepository equipamentoRepository;
    @Mock
    private ManutencaoEquipamentoRepository manutencaoRepository;
    @Mock
    private LaboratorioRepository laboratorioRepository;
    @Mock
    private EquipamentoService equipamentoService;
    @Mock
    private AcessoLaboratorioPolicy acessoPolicy;

    private RelatorioEquipamentosService service;
    private Laboratorio laboratorio;
    private Equipamento equipamento;

    @BeforeEach
    void setUp() {
        TenantContext.definir(UNIDADE_ID);
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC);
        service = new RelatorioEquipamentosService(equipamentoRepository, manutencaoRepository,
                laboratorioRepository, equipamentoService, acessoPolicy, clock);
        Unidade unidade = new Unidade();
        unidade.setPublicId(UNIDADE_ID);
        laboratorio = laboratorio(LAB_ID, "Lab Química", unidade);
        equipamento = Equipamento.builder().id(10L).publicId(EQUIP_ID).laboratorio(laboratorio)
                .nome("Balança").situacao(SituacaoEquipamento.EM_USO).build();
        autenticar(Set.of());
    }

    @AfterEach
    void limpar() {
        TenantContext.limpar();
        SecurityContextHolder.clearContext();
    }

    private static Laboratorio laboratorio(UUID id, String nome, Unidade unidade) {
        Laboratorio lab = new Laboratorio();
        lab.setPublicId(id);
        lab.setNome(nome);
        lab.setUnidade(unidade);
        lab.setAtivo(true);
        return lab;
    }

    /** Coloca na sessão um usuário com os papéis indicados (vazio = sem papel de gestão). */
    private static void autenticar(Set<PapelSistema> papeis) {
        AuthenticatedUser usuario = new AuthenticatedUser(UUID.randomUUID(), papeis, CategoriaCargo.TECNICO,
                Set.of(), SituacaoUsuario.ATIVO, UNIDADE_ID);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(usuario, null, List.of()));
    }

    private void laboratorioExiste() {
        when(laboratorioRepository.findByPublicIdAndUnidadePublicId(LAB_ID, UNIDADE_ID))
                .thenReturn(Optional.of(laboratorio));
    }

    /** Monta uma manutenção do equipamento padrão; datas em texto ISO (ou null). */
    private ManutencaoEquipamento manutencao(Equipamento eq, TipoManutencao tipo, StatusManutencao status,
            String prevista, String abertura, String conclusao) {
        return ManutencaoEquipamento.builder().publicId(UUID.randomUUID()).equipamento(eq)
                .laboratorio(eq.getLaboratorio()).tipo(tipo).status(status)
                .dataPrevista(prevista == null ? null : LocalDate.parse(prevista))
                .dataAbertura(abertura == null ? null : LocalDate.parse(abertura))
                .dataConclusao(conclusao == null ? null : LocalDate.parse(conclusao))
                .build();
    }

    private RelatorioManutencoesResponseDTO gerarManutencoesDoLab(List<ManutencaoEquipamento> manutencoes) {
        laboratorioExiste();
        when(manutencaoRepository.findParaRelatorio(UNIDADE_ID, LAB_ID)).thenReturn(manutencoes);
        return service.gerarManutencoes(null, null, LAB_ID, null, null, null, null, null);
    }

    // ---------------- Escopo (quem pode gerar) ----------------

    @Test
    void gestaoSemLaboratorioVeAUnidadeInteira() {
        autenticar(Set.of(PapelSistema.GESTOR));
        when(equipamentoRepository.findParaRelatorio(UNIDADE_ID, null)).thenReturn(List.of(equipamento));

        RelatorioEquipamentosResponseDTO r = service.gerarEquipamentos(null, null);

        assertEquals(1, r.total());
        assertNull(r.laboratorioNome());
        verify(acessoPolicy, never()).exigirPodeVer(any(UUID.class));
    }

    @Test
    void naoGestaoSemLaboratorioRecebe400() {
        BusinessRuleException erro = assertThrows(BusinessRuleException.class,
                () -> service.gerarEquipamentos(null, null));

        assertEquals("Selecione um laboratório.", erro.getMessage());
        verify(equipamentoRepository, never()).findParaRelatorio(any(), any());
    }

    @Test
    void laboratorioQueNaoPodeVerRecebe403() {
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeVer(LAB_ID);

        assertThrows(AccessDeniedException.class,
                () -> service.gerarManutencoes(null, null, LAB_ID, null, null, null, null, null));
        verify(manutencaoRepository, never()).findParaRelatorio(any(), any());
    }

    @Test
    void equipamentoDeLaboratorioQueNaoPodeVerRecebe403() {
        when(equipamentoService.buscarEntidade(EQUIP_ID)).thenReturn(equipamento);
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeVer(laboratorio);

        assertThrows(AccessDeniedException.class,
                () -> service.gerarManutencoes(null, null, null, EQUIP_ID, null, null, null, null));
        verify(manutencaoRepository, never()).findParaRelatorio(any(), any());
    }

    // ---------------- Relatório de equipamentos ----------------

    @Test
    void equipamentosTrazUltimaManutencaoProximaDataEContagemPorSituacao() {
        laboratorioExiste();
        Equipamento parado = Equipamento.builder().id(11L).publicId(UUID.randomUUID()).laboratorio(laboratorio)
                .nome("Estufa").situacao(SituacaoEquipamento.EM_MANUTENCAO).build();
        when(equipamentoRepository.findParaRelatorio(UNIDADE_ID, LAB_ID)).thenReturn(List.of(equipamento, parado));
        when(manutencaoRepository.findParaRelatorio(UNIDADE_ID, LAB_ID)).thenReturn(List.of(
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.CONCLUIDA, null, "2026-05-01", "2026-05-02"),
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.CONCLUIDA, null, "2026-08-01", "2026-08-03"),
                // Duas pendentes: vale a menor data (29/11, atrasada) e a pior situação.
                manutencao(equipamento, TipoManutencao.CALIBRACAO, StatusManutencao.AGENDADA, "2026-11-29", null, null),
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.AGENDADA, "2027-06-01", null, null)));

        RelatorioEquipamentosResponseDTO r = service.gerarEquipamentos(LAB_ID, null);

        ItemRelatorioEquipamentoDTO balanca = r.itens().get(0);
        assertEquals(LocalDate.parse("2026-08-03"), balanca.ultimaManutencao());
        assertEquals(LocalDate.parse("2026-11-29"), balanca.proximaDataPrevista());
        assertEquals(SituacaoPrazo.ATRASADA, balanca.situacaoPrazo());
        assertEquals("Lab Química", r.laboratorioNome());
        assertEquals(1L, r.porSituacao().get(SituacaoEquipamento.EM_USO));
        assertEquals(1L, r.porSituacao().get(SituacaoEquipamento.EM_MANUTENCAO));
        assertEquals(0L, r.porSituacao().get(SituacaoEquipamento.INATIVO));
    }

    // ---------------- Relatório de manutenções ----------------

    @Test
    void periodoInvertidoRecebe400() {
        BusinessRuleException erro = assertThrows(BusinessRuleException.class,
                () -> service.gerarManutencoes(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-11-01"),
                        LAB_ID, null, null, null, null, null));

        assertEquals("A data final não pode ser anterior à data inicial.", erro.getMessage());
    }

    @Test
    void agendadaCanceladaSemAberturaEntraNoPeriodoPelaDataPrevista() {
        laboratorioExiste();
        when(manutencaoRepository.findParaRelatorio(UNIDADE_ID, LAB_ID)).thenReturn(List.of(
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.CANCELADA, "2026-11-10", null, null),
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.CANCELADA, "2026-10-10", null, null)));

        RelatorioManutencoesResponseDTO r = service.gerarManutencoes(LocalDate.parse("2026-11-01"),
                LocalDate.parse("2026-11-30"), LAB_ID, null, null, null, null, null);

        assertEquals(1, r.total().quantidade());
        assertEquals(LocalDate.parse("2026-11-10"), r.grupos().get(0).itens().get(0).dataPrevista());
    }

    @Test
    void diasParadoContaAteAConclusaoOuAteHoje() {
        ManutencaoEquipamento concluida = manutencao(equipamento, TipoManutencao.CORRETIVA,
                StatusManutencao.CONCLUIDA, null, "2026-11-01", "2026-11-04");
        concluida.setEquipamentoParado(true);
        ManutencaoEquipamento aberta = manutencao(equipamento, TipoManutencao.CORRETIVA,
                StatusManutencao.ABERTA, null, "2026-11-30", null);
        aberta.setEquipamentoParado(true);
        ManutencaoEquipamento semParada = manutencao(equipamento, TipoManutencao.CORRETIVA,
                StatusManutencao.CONCLUIDA, null, "2026-10-01", "2026-10-20");

        RelatorioManutencoesResponseDTO r = gerarManutencoesDoLab(List.of(concluida, aberta, semParada));

        // Ordem do grupo: mais recente primeiro (aberta 30/11, concluída 01/11, sem parada 01/10).
        List<Long> dias = r.grupos().get(0).itens().stream().map(i -> i.diasParado()).toList();
        assertEquals(List.of(2L, 3L, 0L), dias);
        assertEquals(5L, r.total().diasParado());
    }

    @Test
    void percentualNoPrazoIgnoraCorretivasESemDataPrevista() {
        List<ManutencaoEquipamento> lista = List.of(
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.CONCLUIDA, "2026-10-10", "2026-10-10", "2026-10-10"),
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.CONCLUIDA, "2026-09-10", "2026-09-05", "2026-09-08"),
                manutencao(equipamento, TipoManutencao.CALIBRACAO, StatusManutencao.CONCLUIDA, "2026-08-10", "2026-08-12", "2026-08-15"),
                manutencao(equipamento, TipoManutencao.CORRETIVA, StatusManutencao.CONCLUIDA, "2026-07-10", "2026-07-20", "2026-07-21"),
                // Registro retroativo sem data prevista: fora da base do percentual.
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.CONCLUIDA, null, "2026-06-01", "2026-06-01"));

        RelatorioManutencoesResponseDTO r = gerarManutencoesDoLab(lista);

        assertEquals(new BigDecimal("66.7"), r.total().percentualNoPrazo());
        assertEquals(Boolean.FALSE, r.grupos().get(0).itens().get(2).concluidaNoPrazo());
        assertNull(r.grupos().get(0).itens().get(3).concluidaNoPrazo());
    }

    @Test
    void grupoSemBaseTemPercentualNuloECustoNuloContaComoZero() {
        ManutencaoEquipamento comCusto = manutencao(equipamento, TipoManutencao.CORRETIVA,
                StatusManutencao.CONCLUIDA, null, "2026-11-01", "2026-11-02");
        comCusto.setCusto(new BigDecimal("150.50"));
        ManutencaoEquipamento semCusto = manutencao(equipamento, TipoManutencao.CORRETIVA,
                StatusManutencao.CONCLUIDA, null, "2026-10-01", "2026-10-02");

        RelatorioManutencoesResponseDTO r = gerarManutencoesDoLab(List.of(comCusto, semCusto));

        GrupoRelatorioManutencaoDTO grupo = r.grupos().get(0);
        assertNull(grupo.percentualNoPrazo());
        assertEquals(0, new BigDecimal("150.50").compareTo(grupo.custoTotal()));
        assertEquals(2L, grupo.quantidadePorTipo().get(TipoManutencao.CORRETIVA));
    }

    @Test
    void agrupaPorLaboratorioEmOrdemAlfabetica() {
        autenticar(Set.of(PapelSistema.GESTOR));
        Laboratorio outro = laboratorio(UUID.randomUUID(), "Lab Botânica", laboratorio.getUnidade());
        Equipamento doOutro = Equipamento.builder().id(12L).publicId(UUID.randomUUID()).laboratorio(outro)
                .nome("Microscópio").situacao(SituacaoEquipamento.EM_USO).build();
        when(manutencaoRepository.findParaRelatorio(UNIDADE_ID, null)).thenReturn(List.of(
                manutencao(equipamento, TipoManutencao.CORRETIVA, StatusManutencao.CONCLUIDA, null, "2026-11-01", "2026-11-02"),
                manutencao(doOutro, TipoManutencao.CORRETIVA, StatusManutencao.CONCLUIDA, null, "2026-11-01", "2026-11-02")));

        RelatorioManutencoesResponseDTO r = service.gerarManutencoes(null, null, null, null, null, null, null,
                AgrupamentoRelatorioManutencao.LABORATORIO);

        assertEquals(List.of("Lab Botânica", "Lab Química"),
                r.grupos().stream().map(GrupoRelatorioManutencaoDTO::nome).toList());
        assertEquals(2, r.total().quantidade());
    }

    @Test
    void filtroPorSituacaoDoPrazoSoMantemAtrasadas() {
        laboratorioExiste();
        when(manutencaoRepository.findParaRelatorio(UNIDADE_ID, LAB_ID)).thenReturn(List.of(
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.AGENDADA, "2026-11-20", null, null),
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.AGENDADA, "2027-05-20", null, null),
                manutencao(equipamento, TipoManutencao.PREVENTIVA, StatusManutencao.CONCLUIDA, "2026-10-20", "2026-10-20", "2026-10-20")));

        RelatorioManutencoesResponseDTO r = service.gerarManutencoes(null, null, LAB_ID, null, null, null,
                SituacaoPrazo.ATRASADA, null);

        assertEquals(1, r.total().quantidade());
        assertEquals(SituacaoPrazo.ATRASADA, r.grupos().get(0).itens().get(0).situacaoPrazo());
    }

    // Revisão final (I1): nome de equipamento não é único. Duas "Estufa" do mesmo laboratório
    // precisam sair em grupos separados, com o patrimônio no rótulo para distingui-las.
    @Test
    void equipamentosComOMesmoNomeFicamEmGruposSeparados() {
        Equipamento estufaA = Equipamento.builder().id(21L).publicId(UUID.randomUUID()).laboratorio(laboratorio)
                .nome("Estufa").patrimonio("ENT-1").situacao(SituacaoEquipamento.EM_USO).build();
        Equipamento estufaB = Equipamento.builder().id(22L).publicId(UUID.randomUUID()).laboratorio(laboratorio)
                .nome("estufa").patrimonio("ENT-2").situacao(SituacaoEquipamento.EM_USO).build();
        ManutencaoEquipamento ma = manutencao(estufaA, TipoManutencao.CORRETIVA, StatusManutencao.CONCLUIDA, null, "2026-11-01", "2026-11-02");
        ma.setCusto(new BigDecimal("100.00"));
        ManutencaoEquipamento mb = manutencao(estufaB, TipoManutencao.CORRETIVA, StatusManutencao.CONCLUIDA, null, "2026-11-03", "2026-11-04");
        mb.setCusto(new BigDecimal("40.00"));

        RelatorioManutencoesResponseDTO r = gerarManutencoesDoLab(List.of(ma, mb));

        assertEquals(2, r.grupos().size());
        assertEquals(List.of("Estufa — patrimônio ENT-1", "estufa — patrimônio ENT-2"),
                r.grupos().stream().map(GrupoRelatorioManutencaoDTO::nome).toList());
        assertEquals(estufaA.getPublicId(), r.grupos().get(0).id());
        assertEquals(0, new BigDecimal("100.00").compareTo(r.grupos().get(0).custoTotal()));
        assertNull(r.total().id());
    }
}
