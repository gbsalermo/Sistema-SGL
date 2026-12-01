package com.sgl.config;

import java.util.Locale;
import java.util.Set;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Prevents a development or test environment from sending e-mail through a real SMTP server (and
 * thus to real employees) by accident.
 *
 * <p>Production runs without a Spring profile, so this cannot be keyed on "not prod": with e-mail
 * enabled the application refuses to start unless the SMTP host is a local catcher (Mailpit) or real
 * SMTP was explicitly allowed via {@code sgl.mail.smtp-real-permitido}.
 */
@Component
public class MailDesenvolvimentoGuard {

    private static final Set<String> HOSTS_LOCAIS = Set.of("localhost", "127.0.0.1", "::1", "[::1]", "mailpit");

    private final SglMailProperties properties;
    private final String host;

    public MailDesenvolvimentoGuard(SglMailProperties properties, @Value("${spring.mail.host:}") String host) {
        this.properties = properties;
        this.host = host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
    }

    @PostConstruct
    void validar() {
        if (!properties.enabled() || properties.smtpRealPermitido() || HOSTS_LOCAIS.contains(host)) {
            return;
        }
        throw new IllegalStateException("O servidor SMTP configurado ('" + host + "') não é local e o envio de "
                + "e-mail real não foi autorizado. Use um servidor local (SPRING_MAIL_HOST=mailpit, localhost, "
                + "127.0.0.1 ou ::1) ou, em produção, autorize explicitamente definindo "
                + "SGL_MAIL_SMTP_REAL_PERMITIDO=true.");
    }
}
