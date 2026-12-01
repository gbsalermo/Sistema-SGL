package com.sgl.service.alertas;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.sgl.config.SglMailProperties;
import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.AlertaManutencaoEnviadoRepository;
import com.sgl.repository.EquipamentoRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.NotificacaoRepository;
import com.sgl.repository.UnidadeRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.service.PrazoManutencao;
import com.sgl.service.email.SglMailService;

/**
 * Integration test of the orchestration on H2 with a real SMTP catcher (GreenMail). Not
 * transactional on purpose: the alert service commits per maintenance. Rows are removed in @AfterEach.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
class AlertaManutencaoRotinaTest {

    private static final AtomicInteger CODIGO = new AtomicInteger(940000);

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP);

    @DynamicPropertySource
    static void mail(DynamicPropertyRegistry registry) {
        registry.add("sgl.mail.enabled", () -> "true");
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("spring.mail.port", () -> ServerSetupTest.SMTP.getPort());
    }

    @Autowired private AlertaManutencaoRotina rotina;
    @Autowired private AlertaManutencaoService alertaService;
    @Autowired private ResumoAlertaEmail resumoEmail;
    @Autowired private Clock clock;
    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private ManutencaoEquipamentoRepository manutencaoRepository;
    @Autowired private NotificacaoRepository notificacaoRepository;
    @Autowired private AlertaManutencaoEnviadoRepository alertaRepository;

    private final List<Unidade> unidades = new ArrayList<>();
    private final List<Usuario> usuarios = new ArrayList<>();
    private final List<Laboratorio> laboratorios = new ArrayList<>();
    private final List<Equipamento> equipamentos = new ArrayList<>();
    private final List<ManutencaoEquipamento> manutencoes = new ArrayList<>();

    private Unidade unidade;
    private Usuario registrador;
    private LocalDate hoje;

    @BeforeEach
    void setUp() {
        hoje = PrazoManutencao.hoje(clock);
        unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Rotina Email")
                .sigla("RE-" + UUID.randomUUID().toString().substring(0, 6))
                .codigoCorporativo(CODIGO.incrementAndGet()).build());
        unidades.add(unidade);
        registrador = usuario("Registrador", "registrador");
    }

    @AfterEach
    void removerDados() {
        Set<Long> idsUsuarios = Set.copyOf(usuarios.stream().map(Usuario::getId).toList());
        Set<Long> idsManutencoes = Set.copyOf(manutencoes.stream().map(ManutencaoEquipamento::getId).toList());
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

    private Usuario usuario(String nome, String email) {
        Usuario u = new Usuario();
        u.setNome(nome);
        u.setEmail(email);
        // Perfil (legacy) is still required by Usuario in test fixtures.
        u.setPerfil(Perfil.GESTOR);
        u.substituirPapeis(Set.<PapelSistema>of());
        u.setUnidade(unidade);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        u = usuarioRepository.saveAndFlush(u);
        usuarios.add(u);
        return u;
    }

    /** A pending preventive maintenance due in 3 days, in a lab whose responsável is the given user. */
    private void manutencaoPendente(String nomeEquipamento, Usuario responsavel) {
        Laboratorio l = laboratorioRepository.saveAndFlush(Laboratorio.builder().unidade(unidade)
                .nome("Lab " + nomeEquipamento).ativo(true).responsavel(responsavel).build());
        laboratorios.add(l);
        Equipamento e = equipamentoRepository.saveAndFlush(Equipamento.builder().laboratorio(l)
                .nome(nomeEquipamento).situacao(SituacaoEquipamento.EM_USO).build());
        equipamentos.add(e);
        manutencoes.add(manutencaoRepository.saveAndFlush(ManutencaoEquipamento.builder().equipamento(e)
                .laboratorio(l).registradoPor(registrador).tipo(TipoManutencao.PREVENTIVA)
                .status(StatusManutencao.AGENDADA).dataPrevista(hoje.plusDays(3)).build()));
    }

    private long notificacoesDe(Usuario u) {
        return notificacaoRepository.findByDestinatarioPublicIdOrderByCriadaEmDesc(u.getPublicId(),
                Pageable.unpaged()).size();
    }

    // The routine scans the whole shared H2, so rows left by other test classes may add recipients;
    // assertions look only at the addresses created by this test.
    private List<String> destinatariosRecebidos(Usuario... meus) throws Exception {
        Set<String> enderecos = Set.of(java.util.Arrays.stream(meus).map(Usuario::getEmail).toArray(String[]::new));
        List<String> para = new ArrayList<>();
        for (var m : greenMail.getReceivedMessages()) {
            String destino = m.getAllRecipients()[0].toString();
            if (enderecos.contains(destino)) {
                para.add(destino);
            }
        }
        return para;
    }

    @Test
    void enviaUmEmailPorDestinatarioComAvisos() throws Exception {
        Usuario um = usuario("Resp Um", "resp.um@exemplo.test");
        Usuario dois = usuario("Resp Dois", "resp.dois@exemplo.test");
        manutencaoPendente("Autoclave", um);
        manutencaoPendente("Estufa", dois);

        ResultadoRotinaAlertas resultado = rotina.executar();

        assertThat(resultado.destinatarios()).isGreaterThanOrEqualTo(2);
        assertThat(resultado.emailsEnviados()).isGreaterThanOrEqualTo(2);
        assertThat(greenMail.waitForIncomingEmail(5000, 2)).isTrue();
        assertThat(destinatariosRecebidos(um, dois)).containsExactlyInAnyOrder("resp.um@exemplo.test",
                "resp.dois@exemplo.test");
        assertThat(greenMail.getReceivedMessages()).allSatisfy(m -> assertThat(m.getSubject()).startsWith("[SGL] "));
    }

    @Test
    void destinatarioSemEmailSoRecebeNotificacao() throws Exception {
        Usuario semEmail = usuario("Sem Email", " ");
        manutencaoPendente("Autoclave", semEmail);

        ResultadoRotinaAlertas resultado = rotina.executar();

        assertThat(resultado.destinatarios()).isGreaterThanOrEqualTo(1);
        assertThat(destinatariosRecebidos(semEmail)).isEmpty();
        assertThat(notificacoesDe(semEmail)).isEqualTo(1);
    }

    @Test
    void falhaNoEmailDeUmNaoImpedeOsOutros() throws Exception {
        Usuario invalido = usuario("Invalido", "invalido@@x");
        Usuario valido = usuario("Valido", "valido@exemplo.test");
        manutencaoPendente("Autoclave", invalido);
        manutencaoPendente("Estufa", valido);

        ResultadoRotinaAlertas resultado = rotina.executar();

        assertThat(resultado.destinatarios()).isGreaterThanOrEqualTo(2);
        assertThat(resultado.emailsEnviados()).isGreaterThanOrEqualTo(1);
        assertThat(greenMail.waitForIncomingEmail(5000, 1)).isTrue();
        assertThat(destinatariosRecebidos(invalido, valido)).containsExactly("valido@exemplo.test");
        assertThat(notificacoesDe(invalido)).isEqualTo(1);
        assertThat(notificacoesDe(valido)).isEqualTo(1);
    }

    @Test
    void emailDesligadoNaoEnviaMasRegistraAvisos() {
        Usuario resp = usuario("Resp Off", "resp.off@exemplo.test");
        manutencaoPendente("Autoclave", resp);
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("localhost");
        sender.setPort(ServerSetupTest.SMTP.getPort());
        SglMailService desligado = new SglMailService(sender,
                new SglMailProperties(false, "no-reply@embrapa.br", "x", false));
        // Spec §6: with e-mail disabled nothing is even built.
        ResumoAlertaEmail montadorEspiao = org.mockito.Mockito.spy(resumoEmail);
        AlertaManutencaoRotina rotinaDesligada = new AlertaManutencaoRotina(alertaService, montadorEspiao, desligado,
                clock, "http://localhost");

        ResultadoRotinaAlertas resultado = rotinaDesligada.executar();

        assertThat(resultado.destinatarios()).isGreaterThanOrEqualTo(1);
        assertThat(resultado.emailsEnviados()).isZero();
        assertThat(greenMail.getReceivedMessages()).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(montadorEspiao);
        assertThat(notificacoesDe(resp)).isEqualTo(1);
    }
}
