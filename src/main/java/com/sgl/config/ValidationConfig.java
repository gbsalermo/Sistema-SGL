package com.sgl.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.validation.ClockProvider;

/**
 * Faz o Bean Validation usar o dia de São Paulo.
 *
 * <p>Sem isto, {@code @PastOrPresent} e {@code @FutureOrPresent} usam o fuso da JVM, e em
 * produção nenhum TZ é definido (UTC). Das 21h às 24h em São Paulo já é "amanhã" em UTC, e
 * uma data de hoje seria rejeitada como passada (ou a de amanhã aceita como hoje).
 *
 * <p>Usamos o bean {@link Clock} existente (que continua em UTC para o JWT) apenas com o fuso
 * trocado ({@code withZone} cria uma cópia; o bean original não muda).
 */
@Configuration
public class ValidationConfig {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @Bean
    ValidationConfigurationCustomizer clockProviderSaoPaulo(ObjectProvider<Clock> clock) {
        // O relógio é buscado a cada validação (getObject dentro do lambda): evita criar o bean cedo demais.
        ClockProvider provider = () -> clock.getObject().withZone(SAO_PAULO);
        return configuration -> configuration.clockProvider(provider);
    }
}
