package com.sgl.service.alertas;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/** Triggers the alert routine every morning (07:00 in São Paulo by default). */
@Component
@RequiredArgsConstructor
public class AlertaManutencaoScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(AlertaManutencaoScheduler.class);

    private static final String CRON_PADRAO = "0 0 7 * * *";

    private final AlertaManutencaoRotina rotina;

    // A blank SGL_ALERTAS_CRON (an empty env line) would otherwise abort startup with an obscure
    // "One-time task" error; the SpEL falls back to the default schedule instead.
    @Scheduled(cron = "#{'${sgl.alertas.cron:}'.trim().isEmpty() ? '" + CRON_PADRAO + "' : '${sgl.alertas.cron}'.trim()}", zone = "America/Sao_Paulo")
    public void diario() {
        try {
            rotina.executar();
        } catch (RuntimeException e) {
            // An exception escaping a @Scheduled method is only logged by Spring; log with context instead.
            LOG.error("Rotina diária de alertas de manutenção falhou", e);
        }
    }
}
