package com.sgl.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** The alert job sends synchronously: the SMTP client must never wait forever on a hung server. */
class SmtpTimeoutsConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class));

    @Test
    void applicationPropertiesDefineSmtpTimeoutsOnTheSender() {
        runner.run(context -> {
            JavaMailSenderImpl sender = (JavaMailSenderImpl) context.getBean(org.springframework.mail.javamail.JavaMailSender.class);
            assertThat(sender.getJavaMailProperties())
                    .containsEntry("mail.smtp.connectiontimeout", "10000")
                    .containsEntry("mail.smtp.timeout", "10000")
                    .containsEntry("mail.smtp.writetimeout", "10000");
        });
    }

    @Test
    void timeoutIsOverridableByEnvironment() {
        runner.withPropertyValues("SPRING_MAIL_TIMEOUT_MS=2500").run(context -> {
            JavaMailSenderImpl sender = (JavaMailSenderImpl) context.getBean(org.springframework.mail.javamail.JavaMailSender.class);
            assertThat(sender.getJavaMailProperties()).containsEntry("mail.smtp.timeout", "2500");
        });
    }
}
