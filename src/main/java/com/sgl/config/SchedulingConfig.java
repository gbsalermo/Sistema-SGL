package com.sgl.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Switched off in the test profile so no job fires during tests. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "sgl.alertas.agendamento-ativo", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
