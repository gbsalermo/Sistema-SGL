package com.sgl.service.alertas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.model.AlertaManutencaoEnviado;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Notificacao;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoAlertaManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.model.enums.TipoReferenciaNotificacao;
import com.sgl.repository.AlertaManutencaoEnviadoRepository;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.NotificacaoRepository;
import com.sgl.repository.UnidadeRepository;
import com.sgl.repository.UsuarioRepository;

/**
 * Integration test on H2. Deliberately NOT @Transactional: the routine records each alert in its
 * own transaction (REQUIRES_NEW), which a test-managed transaction would hide. Rows created here
 * are removed in @AfterEach. The routine scans every unit, so assertions only look at our own data.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
class AlertaManutencaoServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 1);
    private static final AtomicInteger CODIGO = new AtomicInteger(930000);

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private ManutencaoEquipamentoRepository manutencaoRepository;
    @Autowired private NotificacaoRepository notificacaoRepository;
    @Autowired private AlertaManutencaoEnviadoRepository alertaRepository;
    // Spy only to provoke a failure in the middle of a run (H2 cannot be made to fail a read on
    // demand). It sits behind the @Transactional proxy, so the failure crosses the real transaction
    // boundary exactly like a SQL error would; every other call delegates to the real service.
    @MockitoSpyBean private DestinatariosAlertaService destinatariosService;
    @Autowired private RegistroAlertaManutencao registro;
    @Autowired private AlertaManutencaoService service;
    @Autowired private JdbcTemplate jdbc;

    private final List<Unidade> unidades = new ArrayList<>();
    private final List<Usuario> usuarios = new ArrayList<>();
    private final List<Laboratorio> laboratorios = new ArrayList<>();
    private final List<Equipamento> equipamentos = new ArrayList<>();
    private final List<ManutencaoEquipamento> manutencoes = new ArrayList<>();

    private Unidade unidade;
    private Usuario registrador;

    @BeforeEach
    void setUp() {
        unidade = novaUnidade();
        // Who registered the maintenance is irrelevant to alerts; a plain user without roles.
        registrador = usuario("Registrador", unidade);
    }

    @AfterEach
    void removerDados() {
        reset(destinatariosService);
        removerFalhaForcada();
        Set<Long> idsUsuarios = ids(usuarios.stream().map(Usuario::getId).toList());
        Set<Long> idsManutencoes = ids(manutencoes.stream().map(ManutencaoEquipamento::getId).toList());
        notificacaoRepository.deleteAll(notificacaoRepository.findAll().stream()
                .filter(n -> idsUsuarios.contains(n.getDestinatario().getId())).toList());
        alertaRepository.deleteAll(alertaRepository.findAll().stream()
                .filter(a -> idsManutencoes.contains(a.getManutencao().getId())).toList());
        manutencoes.forEach(m -> manutencaoRepository.deleteById(m.getId()));
        equipamentos.forEach(e -> equipamentoRepository.deleteById(e.getId()));
        laboratorios.forEach(l -> laboratorioRepository.deleteById(l.getId()));
        usuarios.forEach(u -> usuarioRepository.deleteById(u.getId()));
        unidades.forEach(u -> unidadeRepository.deleteById(u.getId()));
    }

    private static final String FALHA_FORCADA = "ck_teste_falha_notificacao";

    /** A real DB failure (CHECK violation) on every notification that points to this equipment. */
    private void forcarFalhaAoNotificar(Equipamento e) {
        jdbc.execute("ALTER TABLE notificacoes ADD CONSTRAINT " + FALHA_FORCADA
                + " CHECK (referencia_id IS NULL OR referencia_id <> CAST('" + e.getPublicId() + "' AS UUID))");
    }

    private void removerFalhaForcada() {
        jdbc.execute("ALTER TABLE notificacoes DROP CONSTRAINT IF EXISTS " + FALHA_FORCADA);
    }

    private static Set<Long> ids(List<Long> ids) {
        return Set.copyOf(ids);
    }

    // ---------------------------------------------------------------- fixtures

    private Unidade novaUnidade() {
        Unidade u = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Rotina")
                .sigla("UR-" + UUID.randomUUID().toString().substring(0, 6))
                .codigoCorporativo(CODIGO.incrementAndGet()).build());
        unidades.add(u);
        return u;
    }

    private Usuario usuario(String nome, Unidade un, PapelSistema... papeis) {
        Usuario u = new Usuario();
        u.setNome(nome);
        u.setEmail(nome.toLowerCase().replace(' ', '.') + "@exemplo.test");
        // Perfil (legacy) is still required by Usuario in test fixtures.
        u.setPerfil(Perfil.GESTOR);
        u.substituirPapeis(Set.of(papeis));
        u.setUnidade(un);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        u = usuarioRepository.saveAndFlush(u);
        usuarios.add(u);
        return u;
    }

    private Laboratorio lab(String nome, Unidade un, Usuario responsavel) {
        Laboratorio l = laboratorioRepository.saveAndFlush(Laboratorio.builder().unidade(un)
                .nome(nome).ativo(true).responsavel(responsavel).build());
        laboratorios.add(l);
        return l;
    }

    private Equipamento equipamento(String nome, Laboratorio l, SituacaoEquipamento situacao) {
        Equipamento e = equipamentoRepository.saveAndFlush(
                Equipamento.builder().laboratorio(l).nome(nome).situacao(situacao).build());
        equipamentos.add(e);
        return e;
    }

    private ManutencaoEquipamento manutencao(Equipamento e, Laboratorio labGravado, LocalDate dataPrevista,
            StatusManutencao status) {
        ManutencaoEquipamento m = manutencaoRepository.saveAndFlush(ManutencaoEquipamento.builder()
                .equipamento(e).laboratorio(labGravado).registradoPor(registrador)
                .tipo(TipoManutencao.PREVENTIVA).status(status).dataPrevista(dataPrevista).build());
        manutencoes.add(m);
        return m;
    }

    /** Pending preventive maintenance of a fresh equipment in the given lab. */
    private ManutencaoEquipamento pendente(String equipamento, Laboratorio l, LocalDate dataPrevista) {
        return manutencao(equipamento(equipamento, l, SituacaoEquipamento.EM_USO), l, dataPrevista,
                StatusManutencao.AGENDADA);
    }

    private Optional<ResumoDestinatario> resumoDe(List<ResumoDestinatario> resumos, Usuario u) {
        return resumos.stream().filter(r -> r.usuarioId().equals(u.getPublicId())).findFirst();
    }

    private List<Notificacao> notificacoesDe(Usuario u) {
        return notificacaoRepository.findByDestinatarioPublicIdOrderByCriadaEmDesc(u.getPublicId(),
                Pageable.unpaged());
    }

    private boolean registrado(ManutencaoEquipamento m, String chave) {
        return alertaRepository.existsByManutencaoIdAndTipoAlertaAndDataPrevista(m.getId(), chave,
                m.getDataPrevista());
    }

    /** Records a milestone as already sent (an earlier day's run), without notifying anyone. */
    private void semear(ManutencaoEquipamento m, MarcoAlerta marco) {
        registro.gravar(m, List.of(marco), List.of());
    }

    private List<UUID> idsDe(List<ItemAlerta> itens) {
        return itens.stream().map(ItemAlerta::manutencaoId).toList();
    }

    // ---------------------------------------------------------------- tests

    @Test
    void primeiraExecucaoGeraAvisoENotificacao() {
        Usuario resp = usuario("Resp Um", unidade);
        Laboratorio l = lab("Lab. Solos", unidade, resp);
        ManutencaoEquipamento m = pendente("Autoclave", l, HOJE.plusDays(7));

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        ResumoDestinatario r = resumoDe(resumos, resp).orElseThrow();
        assertEquals(resp.getNome(), r.nome());
        assertEquals(resp.getEmail(), r.email());
        assertEquals(1, r.avisosDeHoje().size());
        ItemAlerta item = r.avisosDeHoje().get(0);
        assertEquals(m.getPublicId(), item.manutencaoId());
        assertEquals(TipoAlertaManutencao.D7, item.marco());
        assertEquals(7, item.dias());
        assertEquals("Autoclave", item.equipamentoNome());
        assertEquals("Lab. Solos", item.laboratorioNome());
        assertTrue(r.aindaPendentes().isEmpty());

        List<Notificacao> notificacoes = notificacoesDe(resp);
        assertEquals(1, notificacoes.size());
        Notificacao n = notificacoes.get(0);
        assertEquals("Preventiva vence em 7 dias", n.getTitulo());
        assertEquals("Autoclave · Lab. Solos · prevista 08/12/2026", n.getMensagem());
        assertEquals(TipoReferenciaNotificacao.EQUIPAMENTO, n.getReferenciaTipo());
        assertEquals(m.getEquipamento().getPublicId(), n.getReferenciaId());
        assertTrue(registrado(m, "D7"));
    }

    @Test
    void segundaExecucaoNoMesmoDiaNaoDuplica() {
        Usuario resp = usuario("Resp Dois", unidade);
        pendente("Estufa", lab("Lab A", unidade, resp), HOJE.plusDays(3));

        service.executar(HOJE);
        List<ResumoDestinatario> segunda = service.executar(HOJE);

        assertTrue(resumoDe(segunda, resp).isEmpty());
        assertEquals(1, notificacoesDe(resp).size());
    }

    @Test
    void reagendarRecomecaOsMarcos() {
        Usuario resp = usuario("Resp Tres", unidade);
        ManutencaoEquipamento m = pendente("Estufa", lab("Lab A", unidade, resp), HOJE.plusDays(7));
        service.executar(HOJE);

        m = manutencaoRepository.findById(m.getId()).orElseThrow();
        m.setDataPrevista(HOJE.plusDays(5));
        manutencaoRepository.saveAndFlush(m);
        List<ResumoDestinatario> resumos = service.executar(HOJE);

        assertEquals(TipoAlertaManutencao.D7, resumoDe(resumos, resp).orElseThrow().avisosDeHoje().get(0).marco());
        assertEquals(2, notificacoesDe(resp).size());
    }

    @Test
    void diaSemRodarEnviaOMarcoAtualNoDiaSeguinte() {
        Usuario resp = usuario("Resp Quatro", unidade);
        pendente("Estufa", lab("Lab A", unidade, resp), HOJE.plusDays(9));

        List<ResumoDestinatario> dia9 = service.executar(HOJE);
        // Routine did not run on days 8 and 7: on day 6 the current milestone (D7) still goes out.
        List<ResumoDestinatario> dia6 = service.executar(HOJE.plusDays(3));

        assertEquals(TipoAlertaManutencao.JANELA, resumoDe(dia9, resp).orElseThrow().avisosDeHoje().get(0).marco());
        ItemAlerta d7 = resumoDe(dia6, resp).orElseThrow().avisosDeHoje().get(0);
        assertEquals(TipoAlertaManutencao.D7, d7.marco());
        assertEquals(6, d7.dias());
        assertEquals(2, notificacoesDe(resp).size());
    }

    @Test
    void atraso15DiasNotificaResponsavelEGestores() {
        Usuario resp = usuario("Resp Cinco", unidade);
        Usuario gestor = usuario("Gestor Cinco", unidade, PapelSistema.GESTOR);
        Usuario local = usuario("Local Cinco", unidade, PapelSistema.ADMINISTRADOR_LOCAL);
        ManutencaoEquipamento m = pendente("Autoclave", lab("Lab A", unidade, resp), HOJE.minusDays(15));

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        assertEquals(TipoAlertaManutencao.ATRASO, resumoDe(resumos, resp).orElseThrow().avisosDeHoje().get(0).marco());
        assertEquals(TipoAlertaManutencao.ESCALONAMENTO,
                resumoDe(resumos, gestor).orElseThrow().avisosDeHoje().get(0).marco());
        assertEquals(TipoAlertaManutencao.ESCALONAMENTO,
                resumoDe(resumos, local).orElseThrow().avisosDeHoje().get(0).marco());
        assertEquals("Preventiva atrasada há 15 dias", notificacoesDe(gestor).get(0).getTitulo());
        assertEquals(1, notificacoesDe(resp).size());
        assertTrue(registrado(m, "ATRASO_SEMANA_2"));
        assertTrue(registrado(m, "ESCALONAMENTO"));
    }

    @Test
    void mesmaPessoaPorDoisCaminhosRecebeUmaNotificacaoComOMarcoMaisGrave() {
        // Responsável who is also a gestor of the unit.
        Usuario ambos = usuario("Resp Gestor", unidade, PapelSistema.GESTOR);
        ManutencaoEquipamento m = pendente("Autoclave", lab("Lab A", unidade, ambos), HOJE.minusDays(15));
        // Lab without responsável: the gestor gets its weekly alert and the escalation.
        ManutencaoEquipamento semResp = pendente("Mufla", lab("Lab B", unidade, null), HOJE.minusDays(16));

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        ResumoDestinatario r = resumoDe(resumos, ambos).orElseThrow();
        assertEquals(List.of(semResp.getPublicId(), m.getPublicId()), idsDe(r.avisosDeHoje()));
        assertTrue(r.avisosDeHoje().stream().allMatch(i -> i.marco() == TipoAlertaManutencao.ESCALONAMENTO));
        assertEquals(2, notificacoesDe(ambos).size());
        // Every milestone is still recorded.
        assertTrue(registrado(m, "ATRASO_SEMANA_2"));
        assertTrue(registrado(m, "ESCALONAMENTO"));
        assertTrue(registrado(semResp, "ATRASO_SEMANA_2"));
        assertTrue(registrado(semResp, "ESCALONAMENTO"));
    }

    @Test
    void equipamentoInativoESemDataPrevistaSaoIgnorados() {
        Usuario resp = usuario("Resp Seis", unidade);
        Laboratorio l = lab("Lab A", unidade, resp);
        ManutencaoEquipamento inativo = manutencao(equipamento("Velho", l, SituacaoEquipamento.INATIVO), l,
                HOJE.minusDays(3), StatusManutencao.AGENDADA);
        manutencao(equipamento("Sem data", l, SituacaoEquipamento.EM_USO), l, null, StatusManutencao.ABERTA);
        ManutencaoEquipamento concluida = manutencao(equipamento("Pronto", l, SituacaoEquipamento.EM_USO), l,
                HOJE.minusDays(3), StatusManutencao.CONCLUIDA);

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        assertTrue(resumoDe(resumos, resp).isEmpty());
        assertTrue(notificacoesDe(resp).isEmpty());
        assertFalse(registrado(inativo, "ATRASO_SEMANA_0"));
        assertFalse(registrado(concluida, "ATRASO_SEMANA_0"));
    }

    @Test
    void usaOLaboratorioAtualDoEquipamento() {
        Usuario antigo = usuario("Resp Antigo", unidade);
        Usuario atual = usuario("Resp Atual", unidade);
        Laboratorio labAntigo = lab("Lab Antigo", unidade, antigo);
        Laboratorio labAtual = lab("Lab Atual", unidade, atual);
        // The maintenance keeps the lab it was registered in; the equipment has since moved.
        manutencao(equipamento("Autoclave", labAtual, SituacaoEquipamento.EM_USO), labAntigo, HOJE,
                StatusManutencao.AGENDADA);

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        ItemAlerta item = resumoDe(resumos, atual).orElseThrow().avisosDeHoje().get(0);
        assertEquals(TipoAlertaManutencao.D0, item.marco());
        assertEquals("Lab Atual", item.laboratorioNome());
        assertTrue(resumoDe(resumos, antigo).isEmpty());
        assertTrue(notificacoesDe(antigo).isEmpty());
    }

    @Test
    void aindaPendentesDoResponsavelExcluiNoPrazo() {
        Usuario resp = usuario("Resp Sete", unidade);
        Laboratorio l = lab("Lab A", unidade, resp);
        Laboratorio outroLab = lab("Lab B", unidade, usuario("Outro Resp", unidade));
        ManutencaoEquipamento aviso = pendente("Estufa", l, HOJE.plusDays(7));
        ManutencaoEquipamento proxima = pendente("Balança", l, HOJE.plusDays(20));
        ManutencaoEquipamento atrasada = pendente("Mufla", l, HOJE.minusDays(3));
        pendente("Centrífuga", l, HOJE.plusDays(60)); // NO_PRAZO
        pendente("Alheio", outroLab, HOJE.minusDays(30)); // not this person's lab
        // Their milestones were already sent on earlier days.
        semear(proxima, new MarcoAlerta(TipoAlertaManutencao.JANELA, 0));
        semear(atrasada, new MarcoAlerta(TipoAlertaManutencao.ATRASO, 0));

        ResumoDestinatario r = resumoDe(service.executar(HOJE), resp).orElseThrow();

        assertEquals(List.of(aviso.getPublicId()), idsDe(r.avisosDeHoje()));
        assertEquals(List.of(atrasada.getPublicId(), proxima.getPublicId()), idsDe(r.aindaPendentes()));
        assertTrue(r.aindaPendentes().stream().allMatch(i -> i.marco() == null));
        assertEquals(20, r.aindaPendentes().get(1).dias());
    }

    @Test
    void aindaPendentesDoGestorSoTrazAtrasoDe15DiasOuMais() {
        Usuario gestor = usuario("Gestor Oito", unidade, PapelSistema.GESTOR);
        Usuario resp = usuario("Resp Oito", unidade);
        Laboratorio comResp = lab("Lab A", unidade, resp);
        Laboratorio semResp = lab("Lab B", unidade, null);
        ManutencaoEquipamento aviso = pendente("Autoclave", comResp, HOJE.minusDays(15));
        ManutencaoEquipamento muitoAtrasada = pendente("Mufla", comResp, HOJE.minusDays(20));
        ManutencaoEquipamento poucoAtrasada = pendente("Estufa", comResp, HOJE.minusDays(5));
        ManutencaoEquipamento proximaSemResp = pendente("Balança", semResp, HOJE.plusDays(10));
        pendente("Centrífuga", semResp, HOJE.plusDays(60)); // NO_PRAZO
        semear(muitoAtrasada, new MarcoAlerta(TipoAlertaManutencao.ATRASO, 2));
        semear(muitoAtrasada, new MarcoAlerta(TipoAlertaManutencao.ESCALONAMENTO, 0));
        semear(poucoAtrasada, new MarcoAlerta(TipoAlertaManutencao.ATRASO, 0));
        semear(proximaSemResp, new MarcoAlerta(TipoAlertaManutencao.JANELA, 0));

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        ResumoDestinatario g = resumoDe(resumos, gestor).orElseThrow();
        assertEquals(List.of(aviso.getPublicId()), idsDe(g.avisosDeHoje()));
        assertEquals(List.of(muitoAtrasada.getPublicId(), proximaSemResp.getPublicId()), idsDe(g.aindaPendentes()));
        ResumoDestinatario r = resumoDe(resumos, resp).orElseThrow();
        assertEquals(List.of(muitoAtrasada.getPublicId(), poucoAtrasada.getPublicId()), idsDe(r.aindaPendentes()));
    }

    @Test
    void falhaDeLeituraEmUmaManutencaoNaoPerdeOsResumosDasOutras() {
        Usuario resp = usuario("Resp Falha", unidade);
        ManutencaoEquipamento saudavel = pendente("Saudavel", lab("Lab A", unidade, resp), HOJE.plusDays(3));
        Unidade unidadeQuebrada = novaUnidade();
        pendente("Quebrada", lab("Lab B", unidadeQuebrada, usuario("Resp Quebrado", unidadeQuebrada)),
                HOJE.plusDays(7));
        // A repository error crossing a transactional boundary marks a surrounding transaction
        // rollback-only; on PostgreSQL that would make the whole run throw at commit.
        doThrow(new QueryTimeoutException("falha simulada")).when(destinatariosService)
                .gestoresDaUnidade(unidadeQuebrada.getId());

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        ResumoDestinatario r = resumoDe(resumos, resp).orElseThrow();
        assertEquals(List.of(saudavel.getPublicId()), idsDe(r.avisosDeHoje()));
    }

    @Test
    void registroConcorrenteDoMesmoAlertaNaoDerrubaARotina() {
        Usuario resp = usuario("Resp Nove", unidade);
        ManutencaoEquipamento m = pendente("Estufa", lab("Lab A", unidade, resp), HOJE.plusDays(7));
        MarcoAlerta d7 = new MarcoAlerta(TipoAlertaManutencao.D7, 0);

        semear(m, d7);
        assertThrows(DataIntegrityViolationException.class, () -> semear(m, d7));

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        assertTrue(resumoDe(resumos, resp).isEmpty());
        assertTrue(notificacoesDe(resp).isEmpty());
    }

    @Test
    void semNinguemParaReceberRegistraOAvisoSemNotificar() {
        Unidade semGestores = novaUnidade();
        ManutencaoEquipamento m = pendente("Estufa", lab("Lab Órfão", semGestores, null), HOJE.minusDays(1));

        service.executar(HOJE);

        assertTrue(registrado(m, "ATRASO_SEMANA_0"));
        UUID equipamentoId = m.getEquipamento().getPublicId();
        assertTrue(notificacaoRepository.findAll().stream().noneMatch(n -> equipamentoId.equals(n.getReferenciaId())));
    }

    @Test
    void registroGravaAChaveDoMarco() {
        Usuario resp = usuario("Resp Dez", unidade);
        ManutencaoEquipamento m = pendente("Estufa", lab("Lab A", unidade, resp), HOJE.minusDays(14));

        semear(m, new MarcoAlerta(TipoAlertaManutencao.ATRASO, 2));

        AlertaManutencaoEnviado a = alertaRepository.findAll().stream()
                .filter(x -> x.getManutencao().getId().equals(m.getId())).findFirst().orElseThrow();
        assertEquals("ATRASO_SEMANA_2", a.getTipoAlerta());
        assertEquals(m.getDataPrevista(), a.getDataPrevista());
    }

    @Test
    void falhaAoGravarNotificacaoNaoMarcaOAlertaComoEnviado() {
        Usuario resp = usuario("Resp Onze", unidade);
        Laboratorio l = lab("Lab A", unidade, resp);
        ManutencaoEquipamento quebrada = pendente("Autoclave", l, HOJE.plusDays(5));
        ManutencaoEquipamento ok = pendente("Estufa", l, HOJE.plusDays(6));
        forcarFalhaAoNotificar(quebrada.getEquipamento());

        List<ResumoDestinatario> resumos = service.executar(HOJE);

        // The failing maintenance rolled back as a unit: no "sent" row, no notification.
        assertFalse(registrado(quebrada, "D7"));
        // The other maintenance of the same run went through.
        assertTrue(registrado(ok, "D7"));
        ResumoDestinatario r = resumoDe(resumos, resp).orElseThrow();
        assertEquals(List.of(ok.getPublicId()), idsDe(r.avisosDeHoje()));
        assertEquals(List.of(ok.getEquipamento().getPublicId()),
                notificacoesDe(resp).stream().map(Notificacao::getReferenciaId).toList());

        // Not marked as sent, so the next run delivers it.
        removerFalhaForcada();
        List<ResumoDestinatario> depois = service.executar(HOJE);
        assertEquals(List.of(quebrada.getPublicId()), idsDe(resumoDe(depois, resp).orElseThrow().avisosDeHoje()));
        assertTrue(registrado(quebrada, "D7"));
        assertEquals(2, notificacoesDe(resp).size());
    }
}
