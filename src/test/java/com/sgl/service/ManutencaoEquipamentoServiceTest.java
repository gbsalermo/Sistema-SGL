package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sgl.dto.request.CancelamentoManutencaoRequestDTO;
import com.sgl.dto.request.ConclusaoManutencaoRequestDTO;
import com.sgl.dto.request.ManutencaoEquipamentoRequestDTO;
import com.sgl.dto.response.ManutencaoEquipamentoResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.tenant.TenantContext;

/**
 * Testes unitários de {@link ManutencaoEquipamentoService}.
 *
 * O tenant e o usuário da sessão vivem em ThreadLocals (TenantContext e SecurityContextHolder);
 * por isso o setUp os define e o @AfterEach sempre os limpa. Os repositórios são mockados:
 * a consulta "existe aberta e parada?" é simulada com when(...), e o comportamento real dela
 * é provado à parte em ManutencaoEquipamentoRepositoryTest.
 */
@ExtendWith(MockitoExtension.class)
class ManutencaoEquipamentoServiceTest {

    private static final UUID UNIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID LAB_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID MANUT_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID USUARIO_ID = UUID.fromString("00000000-0000-0000-0000-000000000006");

    @Mock
    private ManutencaoEquipamentoRepository manutencaoRepository;
    @Mock
    private EquipamentoRepository equipamentoRepository;
    @Mock
    private EquipamentoService equipamentoService;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private AcessoLaboratorioPolicy acessoPolicy;

    @InjectMocks
    private ManutencaoEquipamentoService service;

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
        laboratorio.setNome("Lab Química");
        laboratorio.setUnidade(unidade);
        equipamento = Equipamento.builder()
                .id(10L).publicId(EQUIP_ID).laboratorio(laboratorio).nome("Balança").build();
        usuario = new Usuario();
        usuario.setPublicId(USUARIO_ID);
        usuario.setNome("Maria");
    }

    @AfterEach
    void limpar() {
        TenantContext.limpar();
        SecurityContextHolder.clearContext();
    }

    // ---------- auxiliares ----------

    private ManutencaoEquipamentoRequestDTO requestAberta(boolean parado) {
        ManutencaoEquipamentoRequestDTO dto = new ManutencaoEquipamentoRequestDTO();
        dto.setTipo(TipoManutencao.CORRETIVA);
        dto.setDataAbertura(LocalDate.now().minusDays(3));
        dto.setEquipamentoParado(parado);
        dto.setDescricaoProblema("  Não liga  ");
        return dto;
    }

    private void equipamentoEncontrado() {
        when(equipamentoService.buscarEntidade(EQUIP_ID)).thenReturn(equipamento);
    }

    private void usuarioEncontrado() {
        when(usuarioRepository.findByPublicId(USUARIO_ID)).thenReturn(Optional.of(usuario));
    }

    /** saveAndFlush devolve a própria entidade, como o JPA faria. */
    private void salvarDevolveArgumento() {
        when(manutencaoRepository.saveAndFlush(any(ManutencaoEquipamento.class)))
                .thenAnswer(i -> i.getArgument(0));
    }

    /** Simula a consulta "existe manutenção ABERTA que deixa o equipamento parado?". */
    private void existeAbertaParada(boolean existe) {
        when(manutencaoRepository.existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(
                10L, StatusManutencao.ABERTA)).thenReturn(existe);
    }

    private ManutencaoEquipamento manutencaoExistente(StatusManutencao status) {
        ManutencaoEquipamento m = ManutencaoEquipamento.builder()
                .id(20L).publicId(MANUT_ID).equipamento(equipamento).laboratorio(laboratorio)
                .tipo(TipoManutencao.CORRETIVA).status(status).equipamentoParado(true)
                .dataAbertura(LocalDate.now().minusDays(5)).registradoPor(usuario).build();
        when(manutencaoRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(MANUT_ID, UNIDADE_ID))
                .thenReturn(Optional.of(m));
        return m;
    }

    private ConclusaoManutencaoRequestDTO conclusao(LocalDate data) {
        ConclusaoManutencaoRequestDTO dto = new ConclusaoManutencaoRequestDTO();
        dto.setDataConclusao(data);
        dto.setServicoRealizado("Troca da placa");
        return dto;
    }

    // ---------- registrar ----------

    @Test
    void registrarAbertaComParadoColocaEquipamentoEmManutencao() {
        equipamentoEncontrado();
        usuarioEncontrado();
        salvarDevolveArgumento();
        existeAbertaParada(true);

        ManutencaoEquipamentoResponseDTO resposta = service.registrar(EQUIP_ID, requestAberta(true));

        assertEquals(StatusManutencao.ABERTA, resposta.getStatus());
        assertEquals("Não liga", resposta.getDescricaoProblema());
        assertEquals(SituacaoEquipamento.EM_MANUTENCAO, equipamento.getSituacao());
        // O equipamento é persistido de forma explícita, sem depender só do estado gerenciado.
        verify(equipamentoRepository).save(equipamento);
        verify(acessoPolicy).exigirPodeGerir(laboratorio);
    }

    @Test
    void registrarRetroativoConcluidoNaoAlteraSituacao() {
        equipamentoEncontrado();
        usuarioEncontrado();
        salvarDevolveArgumento();
        existeAbertaParada(false);
        ManutencaoEquipamentoRequestDTO dto = requestAberta(true);
        dto.setDataConclusao(LocalDate.now().minusDays(1));
        dto.setServicoRealizado("Calibrada");

        ManutencaoEquipamentoResponseDTO resposta = service.registrar(EQUIP_ID, dto);

        assertEquals(StatusManutencao.CONCLUIDA, resposta.getStatus());
        assertEquals(SituacaoEquipamento.EM_USO, equipamento.getSituacao());
        // 3 dias atrás -> 1 dia atrás = 2 dias parado.
        assertEquals(2L, resposta.getDiasParado());
    }

    @Test
    void retroativoSemServicoRealizadoFalha() {
        equipamentoEncontrado();
        usuarioEncontrado();
        ManutencaoEquipamentoRequestDTO dto = requestAberta(false);
        dto.setDataConclusao(LocalDate.now());

        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> service.registrar(EQUIP_ID, dto));

        assertEquals("Informe o serviço realizado para registrar a manutenção como concluída.", e.getMessage());
        verify(manutencaoRepository, never()).saveAndFlush(any());
    }

    @Test
    void conclusaoAntesDaAberturaFalha() {
        equipamentoEncontrado();
        usuarioEncontrado();
        ManutencaoEquipamentoRequestDTO dto = requestAberta(false);
        dto.setDataConclusao(LocalDate.now().minusDays(10));
        dto.setServicoRealizado("Feito");

        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> service.registrar(EQUIP_ID, dto));

        assertEquals("A data de conclusão não pode ser anterior à data de abertura.", e.getMessage());
    }

    @Test
    void equipamentoInativoNaoRecebeManutencao() {
        equipamento.setSituacao(SituacaoEquipamento.INATIVO);
        equipamentoEncontrado();

        assertThrows(BusinessRuleException.class, () -> service.registrar(EQUIP_ID, requestAberta(true)));

        verify(manutencaoRepository, never()).saveAndFlush(any());
    }

    @Test
    void laboratorioFicaFotografado() {
        equipamentoEncontrado();
        usuarioEncontrado();
        salvarDevolveArgumento();
        existeAbertaParada(false);

        service.registrar(EQUIP_ID, requestAberta(false));

        ArgumentCaptor<ManutencaoEquipamento> captor = ArgumentCaptor.forClass(ManutencaoEquipamento.class);
        verify(manutencaoRepository).saveAndFlush(captor.capture());
        assertSame(laboratorio, captor.getValue().getLaboratorio());
        assertSame(usuario, captor.getValue().getRegistradoPor());
    }

    @Test
    void registradoPorUsaUsuarioDaSessaoSemFiltrarPorUnidade() {
        // Admin geral operando outra unidade: a busca é só por publicId (sem unidade).
        equipamentoEncontrado();
        usuarioEncontrado();
        salvarDevolveArgumento();
        existeAbertaParada(false);

        service.registrar(EQUIP_ID, requestAberta(false));

        verify(usuarioRepository).findByPublicId(USUARIO_ID);
        verify(usuarioRepository, never()).findByPublicIdAndUnidadePublicId(any(), any());
    }

    @Test
    void usuarioDaSessaoNaoEncontradoFalhaSemGravar() {
        equipamentoEncontrado();
        when(usuarioRepository.findByPublicId(USUARIO_ID)).thenReturn(Optional.empty());

        assertThrows(BusinessRuleException.class, () -> service.registrar(EQUIP_ID, requestAberta(true)));

        verify(manutencaoRepository, never()).saveAndFlush(any());
    }

    // ---------- concluir / cancelar ----------

    @Test
    void concluirUltimaAbertaVoltaParaEmUso() {
        ManutencaoEquipamento m = manutencaoExistente(StatusManutencao.ABERTA);
        equipamento.setSituacao(SituacaoEquipamento.EM_MANUTENCAO);
        salvarDevolveArgumento();
        existeAbertaParada(false);

        ManutencaoEquipamentoResponseDTO resposta = service.concluir(MANUT_ID, conclusao(LocalDate.now()));

        assertEquals(StatusManutencao.CONCLUIDA, resposta.getStatus());
        assertEquals(SituacaoEquipamento.EM_USO, equipamento.getSituacao());
        assertEquals("Troca da placa", m.getServicoRealizado());
        verify(equipamentoRepository).save(equipamento);
    }

    @Test
    void concluirUmaDeDuasAbertasMantemEmManutencao() {
        manutencaoExistente(StatusManutencao.ABERTA);
        equipamento.setSituacao(SituacaoEquipamento.EM_MANUTENCAO);
        salvarDevolveArgumento();
        // Sobrou outra manutenção aberta e parada: o equipamento continua em manutenção.
        existeAbertaParada(true);

        service.concluir(MANUT_ID, conclusao(LocalDate.now()));

        assertEquals(SituacaoEquipamento.EM_MANUTENCAO, equipamento.getSituacao());
    }

    @Test
    void concluirComDataAnteriorAAberturaFalha() {
        manutencaoExistente(StatusManutencao.ABERTA);

        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> service.concluir(MANUT_ID, conclusao(LocalDate.now().minusDays(30))));

        assertEquals("A data de conclusão não pode ser anterior à data de abertura.", e.getMessage());
    }

    @Test
    void cancelarExigeStatusAberta() {
        manutencaoExistente(StatusManutencao.CONCLUIDA);
        CancelamentoManutencaoRequestDTO dto = new CancelamentoManutencaoRequestDTO();
        dto.setMotivo("Engano");

        assertThrows(BusinessRuleException.class, () -> service.cancelar(MANUT_ID, dto));

        verify(manutencaoRepository, never()).saveAndFlush(any());
    }

    @Test
    void cancelarAbertaLiberaEquipamento() {
        ManutencaoEquipamento m = manutencaoExistente(StatusManutencao.ABERTA);
        equipamento.setSituacao(SituacaoEquipamento.EM_MANUTENCAO);
        salvarDevolveArgumento();
        existeAbertaParada(false);
        CancelamentoManutencaoRequestDTO dto = new CancelamentoManutencaoRequestDTO();
        dto.setMotivo("  Engano  ");

        service.cancelar(MANUT_ID, dto);

        assertEquals(StatusManutencao.CANCELADA, m.getStatus());
        assertEquals("Engano", m.getMotivoCancelamento());
        assertEquals(SituacaoEquipamento.EM_USO, equipamento.getSituacao());
    }

    @Test
    void atualizarNaoAceitaCancelada() {
        manutencaoExistente(StatusManutencao.CANCELADA);

        assertThrows(BusinessRuleException.class, () -> service.atualizar(MANUT_ID, requestAberta(true)));
    }

    @Test
    void atualizarConcluidaSemDataConclusaoFalha() {
        manutencaoExistente(StatusManutencao.CONCLUIDA);
        ManutencaoEquipamentoRequestDTO dto = requestAberta(true);
        dto.setServicoRealizado("Ajuste");

        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> service.atualizar(MANUT_ID, dto));

        assertEquals("Informe a data de conclusão para uma manutenção concluída.", e.getMessage());
        verify(manutencaoRepository, never()).saveAndFlush(any());
        verify(equipamentoRepository, never()).save(any());
    }

    @Test
    void atualizarAbertaParaNaoParadaLiberaEquipamento() {
        manutencaoExistente(StatusManutencao.ABERTA);
        equipamento.setSituacao(SituacaoEquipamento.EM_MANUTENCAO);
        salvarDevolveArgumento();
        existeAbertaParada(false);

        service.atualizar(MANUT_ID, requestAberta(false));

        assertEquals(SituacaoEquipamento.EM_USO, equipamento.getSituacao());
    }

    @Test
    void situacaoInativaNaoEhAlteradaPeloRecalculo() {
        manutencaoExistente(StatusManutencao.CONCLUIDA);
        equipamento.setSituacao(SituacaoEquipamento.INATIVO);
        salvarDevolveArgumento();
        ManutencaoEquipamentoRequestDTO dto = requestAberta(true);
        dto.setDataConclusao(LocalDate.now().minusDays(1));
        dto.setServicoRealizado("Ajuste");

        service.atualizar(MANUT_ID, dto);

        assertEquals(SituacaoEquipamento.INATIVO, equipamento.getSituacao());
        verify(manutencaoRepository, never())
                .existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(anyLong(), eq(StatusManutencao.ABERTA));
    }

    // ---------- isolamento de unidade ----------

    @Test
    void manutencaoDeOutraUnidadeRetorna404() {
        // O repositório filtra pela unidade atual; para outra unidade não devolve nada.
        when(manutencaoRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(MANUT_ID, UNIDADE_ID))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.concluir(MANUT_ID, conclusao(LocalDate.now())));
        assertThrows(ResourceNotFoundException.class, () -> service.atualizar(MANUT_ID, requestAberta(true)));
        verify(manutencaoRepository, never()).saveAndFlush(any());
    }

    @Test
    void semTenantAtivoFalha() {
        TenantContext.limpar();

        assertThrows(BusinessRuleException.class, () -> service.cancelar(MANUT_ID, new CancelamentoManutencaoRequestDTO()));
    }
}
