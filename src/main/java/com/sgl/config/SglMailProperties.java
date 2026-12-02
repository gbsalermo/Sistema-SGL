package com.sgl.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * E-mail settings. {@code enabled=false} turns every send into a no-op; {@code smtpRealPermitido}
 * is the explicit opt-in that lets a non-local SMTP host be used (see {@link MailDesenvolvimentoGuard}).
 */
@ConfigurationProperties("sgl.mail")
public record SglMailProperties(boolean enabled, String from, String fromNome, boolean smtpRealPermitido) {
}
