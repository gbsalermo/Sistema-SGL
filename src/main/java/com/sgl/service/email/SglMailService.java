package com.sgl.service.email;

import com.sgl.config.SglMailProperties;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class SglMailService {

    private static final Logger log = LoggerFactory.getLogger(SglMailService.class);

    // The no-reply address is shared with other unit systems, so the sender name, the subject
    // prefix and the footer must say the e-mail comes from the SGL.
    static final String NOME_REMETENTE_PADRAO = "Sistema SGL - noreply";
    static final String ENDERECO_REMETENTE_PADRAO = "no-reply@embrapa.br";
    static final String PREFIXO_ASSUNTO = "[SGL] ";
    static final String RODAPE = "Mensagem automática do Sistema SGL – Embrapa Mandioca e Fruticultura. "
            + "Não responda a este e-mail; em caso de dúvida, fale com o responsável pelo SGL.";

    private static final java.util.regex.Pattern ADDRESS = java.util.regex.Pattern.compile("[\\w.+-]+@[\\w.-]+");

    private final JavaMailSender mailSender;
    private final SglMailProperties properties;
    private final String nomeRemetente;
    private final String enderecoRemetente;

    public SglMailService(JavaMailSender mailSender, SglMailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
        // A blank override (e.g. an empty env line) must not strip the SGL name from the sender.
        this.nomeRemetente = StringUtils.hasText(properties.fromNome()) ? properties.fromNome()
                : NOME_REMETENTE_PADRAO;
        this.enderecoRemetente = StringUtils.hasText(properties.from()) ? properties.from()
                : ENDERECO_REMETENTE_PADRAO;
    }

    /** False when e-mail is switched off, so callers can skip building messages that would be dropped. */
    public boolean habilitado() {
        return properties.enabled();
    }

    /** Sends the message; never throws. Returns false when disabled or when sending failed. */
    public boolean enviar(MensagemEmail mensagem) {
        if (!properties.enabled()) {
            return false;
        }
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    "UTF-8");
            helper.setFrom(new InternetAddress(enderecoRemetente, nomeRemetente, "UTF-8"));
            helper.setTo(mensagem.para());
            helper.setSubject(comPrefixo(mensagem.assunto()));
            helper.setText(mensagem.texto() + "\n\n-- \n" + RODAPE, htmlComRodape(mensagem.html()));
            mailSender.send(mime);
            log.info("E-mail enviado: para={} assunto={}", mascarar(mensagem.para()), mensagem.assunto());
            return true;
        } catch (Exception e) {
            log.error("Falha ao enviar e-mail: para={} assunto={} erro={}", mascarar(mensagem.para()),
                    mensagem.assunto(), e.getClass().getSimpleName());
            log.debug("Detalhe da falha de envio: {}", mascararEnderecos(e.getMessage()));
            return false;
        }
    }

    private static String comPrefixo(String assunto) {
        return assunto != null && assunto.startsWith(PREFIXO_ASSUNTO) ? assunto : PREFIXO_ASSUNTO + assunto;
    }

    // RODAPE is a constant without markup characters, so it needs no escaping.
    private static String htmlComRodape(String html) {
        return "<html><body style=\"font-family:'Segoe UI',Arial,sans-serif;color:#333333;\">" + html
                + "<p style=\"margin-top:24px;color:#888888;font-size:12px;\">" + RODAPE
                + "</p></body></html>";
    }

    // Exception messages (e.g. "Invalid Addresses: joao@x") can carry the full recipient; the stack
    // trace is dropped on purpose and any address in the message is masked.
    static String mascararEnderecos(String texto) {
        return texto == null ? "" : ADDRESS.matcher(texto).replaceAll(m -> mascarar(m.group()));
    }

    /** Keeps only the first character of the local part so logs do not carry full addresses. */
    static String mascarar(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] partes = email.split("@", 2);
        return (partes[0].isEmpty() ? "***" : partes[0].charAt(0) + "***") + "@" + partes[1];
    }
}
