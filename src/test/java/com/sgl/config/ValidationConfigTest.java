package com.sgl.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.validation.Validator;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.PastOrPresent;

/**
 * Prova que @PastOrPresent / @FutureOrPresent usam o dia de São Paulo, e não o fuso da JVM.
 *
 * O relógio fixo está em 2026-12-01T01:30Z: em UTC já é dia 01/12, mas em São Paulo (UTC-3)
 * ainda é 30/11 às 22h30. Sem o ClockProvider, "hoje" seria 01/12 e a data de ontem
 * (30/11) seria aceita como "hoje" por engano em produção (que não define TZ).
 */
class ValidationConfigTest {

    @Configuration
    static class RelogioFixo {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-01T01:30:00Z"), ZoneOffset.UTC);
        }
    }

    /** Relógio num futuro distante: só passa se o validador de fato usar o Clock do Spring, não o relógio do sistema. */
    @Configuration
    static class RelogioNoFuturo {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2030-01-01T02:00:00Z"), ZoneOffset.UTC);
        }
    }

    static class Datas {
        @PastOrPresent
        LocalDate passada;
        @FutureOrPresent
        LocalDate futura;
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(RelogioFixo.class, ValidationConfig.class);

    @Test
    void passadoOuPresenteUsaODiaDeSaoPaulo() {
        runner.run(ctx -> {
            Validator v = ctx.getBean(Validator.class);
            Datas d = new Datas();

            d.passada = LocalDate.of(2026, 11, 30); // "hoje" em São Paulo
            assertTrue(v.validateProperty(d, "passada").isEmpty());

            d.passada = LocalDate.of(2026, 12, 1); // ainda é futuro em São Paulo
            assertEquals(1, v.validateProperty(d, "passada").size());
        });
    }

    @Test
    void futuroOuPresenteUsaODiaDeSaoPaulo() {
        runner.run(ctx -> {
            Validator v = ctx.getBean(Validator.class);
            Datas d = new Datas();

            d.futura = LocalDate.of(2026, 11, 30); // "hoje" em São Paulo
            assertTrue(v.validateProperty(d, "futura").isEmpty());

            d.futura = LocalDate.of(2026, 11, 29); // ontem em São Paulo
            assertEquals(1, v.validateProperty(d, "futura").size());
        });
    }

    @Test
    void validadorUsaOClockDoSpringEnaoORelogioDoSistema() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withUserConfiguration(RelogioNoFuturo.class, ValidationConfig.class)
                .run(ctx -> {
                    Validator v = ctx.getBean(Validator.class);
                    Datas d = new Datas();

                    d.passada = LocalDate.of(2029, 12, 31); // "hoje" em São Paulo naquele relógio
                    assertTrue(v.validateProperty(d, "passada").isEmpty());

                    d.passada = LocalDate.of(2030, 1, 1);
                    assertEquals(1, v.validateProperty(d, "passada").size());
                });
    }
}
