package com.sgl.service.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.sgl.config.SglMailProperties;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class SglMailServiceTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP);

    private SglMailService servico(boolean enabled, String fromNome, int porta) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("localhost");
        sender.setPort(porta);
        return new SglMailService(sender, new SglMailProperties(enabled, "no-reply@embrapa.br", fromNome, false));
    }

    private SglMailService servico(String fromNome) {
        return servico(true, fromNome, ServerSetupTest.SMTP.getPort());
    }

    private MimeMessage enviarUm(SglMailService servico, String assunto) {
        boolean enviado = servico.enviar(new MensagemEmail("joao@embrapa.br", assunto, "<p>Corpo</p>", "Corpo"));
        assertThat(enviado).isTrue();
        greenMail.waitForIncomingEmail(5000, 1);
        return greenMail.getReceivedMessages()[0];
    }

    private static String conteudo(MimeMessage mensagem) throws Exception {
        StringBuilder partes = new StringBuilder();
        coletarTextos(mensagem, partes);
        return partes.toString();
    }

    // Decodes every text/* leaf so assertions see the real characters, not quoted-printable.
    private static void coletarTextos(jakarta.mail.Part parte, StringBuilder saida) throws Exception {
        if (parte.isMimeType("multipart/*")) {
            jakarta.mail.Multipart multipart = (jakarta.mail.Multipart) parte.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                coletarTextos(multipart.getBodyPart(i), saida);
            }
        } else if (parte.isMimeType("text/*")) {
            saida.append(parte.getContentType()).append('\n').append(parte.getContent()).append('\n');
        }
    }

    @Test
    void remetenteTemNomeDoSistema() throws Exception {
        MimeMessage recebida = enviarUm(servico("Sistema SGL - noreply"), "Teste");

        InternetAddress remetente = (InternetAddress) recebida.getFrom()[0];
        assertThat(remetente.getPersonal()).isEqualTo("Sistema SGL - noreply");
        assertThat(remetente.getAddress()).isEqualTo("no-reply@embrapa.br");
    }

    @Test
    void nomeEmBrancoUsaOPadrao() throws Exception {
        MimeMessage recebida = enviarUm(servico("  "), "Teste");

        assertThat(((InternetAddress) recebida.getFrom()[0]).getPersonal()).isEqualTo("Sistema SGL - noreply");
    }

    @Test
    void remetenteEmBrancoUsaOEnderecoPadrao() throws Exception {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("localhost");
        sender.setPort(ServerSetupTest.SMTP.getPort());
        SglMailService servico = new SglMailService(sender, new SglMailProperties(true, "  ", "x", false));

        MimeMessage recebida = enviarUm(servico, "Teste");

        assertThat(((InternetAddress) recebida.getFrom()[0]).getAddress()).isEqualTo("no-reply@embrapa.br");
    }

    @Test
    void habilitadoRefleteAConfiguracao() {
        assertThat(servico(true, "x", ServerSetupTest.SMTP.getPort()).habilitado()).isTrue();
        assertThat(servico(false, "x", ServerSetupTest.SMTP.getPort()).habilitado()).isFalse();
    }

    @Test
    void assuntoRecebePrefixoUmaVezSo() throws Exception {
        assertThat(enviarUm(servico("x"), "Resumo").getSubject()).isEqualTo("[SGL] Resumo");
        greenMail.purgeEmailFromAllMailboxes();
        assertThat(enviarUm(servico("x"), "[SGL] x").getSubject()).isEqualTo("[SGL] x");
    }

    @Test
    void rodapeIdentificaOSistema() throws Exception {
        MimeMessage recebida = enviarUm(servico("x"), "Teste");

        String corpo = conteudo(recebida);
        // Each alternative part must carry the footer on its own (the parts are appended text/plain first).
        int inicioHtml = corpo.indexOf("text/html");
        assertThat(inicioHtml).isPositive();
        assertThat(corpo.substring(0, inicioHtml)).contains("Mensagem automática do Sistema SGL");
        assertThat(corpo.substring(inicioHtml)).contains("Mensagem automática do Sistema SGL");
        assertThat(recebida.getContent()).isInstanceOf(jakarta.mail.Multipart.class);
        assertThat(corpo).contains("text/plain").contains("text/html");
    }

    @Test
    void desligadoNaoEnvia() {
        boolean enviado = servico(false, "x", ServerSetupTest.SMTP.getPort())
                .enviar(new MensagemEmail("joao@embrapa.br", "Teste", "<p>a</p>", "a"));

        assertThat(enviado).isFalse();
        assertThat(greenMail.getReceivedMessages()).isEmpty();
    }

    @Test
    void falhaDeSmtpRetornaFalseSemExcecao() {
        // Port 1 has no SMTP server listening.
        SglMailService semServidor = servico(true, "x", 1);

        assertDoesNotThrow(() -> assertThat(
                semServidor.enviar(new MensagemEmail("joao@embrapa.br", "Teste", "<p>a</p>", "a"))).isFalse());
    }

    @Test
    void mascaraEnderecoNosLogs() {
        assertThat(SglMailService.mascarar("joao@embrapa.br")).isEqualTo("j***@embrapa.br");
        assertThat(SglMailService.mascarar(null)).isEqualTo("***");
    }

    @Test
    void mensagemDeExcecaoNaoVazaEnderecoCompleto() {
        assertThat(SglMailService.mascararEnderecos("Invalid Addresses: joao@embrapa.br rejected"))
                .isEqualTo("Invalid Addresses: j***@embrapa.br rejected");
    }
}
