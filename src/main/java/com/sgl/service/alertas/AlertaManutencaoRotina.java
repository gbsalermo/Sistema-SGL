package com.sgl.service.alertas;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.sgl.service.PrazoManutencao;
import com.sgl.service.email.SglMailService;

/**
 * Runs the alert routine and e-mails each summary. Deliberately not transactional: the alert service
 * commits per maintenance, and a failed e-mail must never roll back (or block) the bell notifications.
 */
@Component
public class AlertaManutencaoRotina {

    private static final Logger LOG = LoggerFactory.getLogger(AlertaManutencaoRotina.class);

    private final AlertaManutencaoService alertaService;
    private final ResumoAlertaEmail resumoEmail;
    private final SglMailService mailService;
    private final Clock clock;
    private final String baseUrl;

    public AlertaManutencaoRotina(AlertaManutencaoService alertaService, ResumoAlertaEmail resumoEmail,
            SglMailService mailService, Clock clock, @Value("${sgl.app.base-url}") String baseUrl) {
        this.alertaService = alertaService;
        this.resumoEmail = resumoEmail;
        this.mailService = mailService;
        this.clock = clock;
        this.baseUrl = baseUrl;
    }

    public ResultadoRotinaAlertas executar() {
        LocalDate hoje = PrazoManutencao.hoje(clock);
        List<ResumoDestinatario> resumos = alertaService.executar(hoje);

        int enviados = 0;
        // With e-mail off nothing is built or sent (spec §6); the bell notifications are already saved.
        if (mailService.habilitado()) {
            for (ResumoDestinatario resumo : resumos) {
                if (!StringUtils.hasText(resumo.email())) {
                    continue; // keeps only the bell notification
                }
                if (enviar(resumo)) {
                    enviados++;
                }
            }
        }
        LOG.info("Rotina de alertas de manutenção ({}): {} destinatário(s), {} e-mail(s) enviado(s)", hoje,
                resumos.size(), enviados);
        return new ResultadoRotinaAlertas(resumos.size(), enviados);
    }

    // One bad recipient (build or send error) must not stop the others; SglMailService already never throws.
    private boolean enviar(ResumoDestinatario resumo) {
        try {
            return mailService.enviar(resumoEmail.montar(resumo, baseUrl));
        } catch (RuntimeException e) {
            LOG.error("Falha ao montar/enviar o resumo de alertas: usuario={} erro={}", resumo.usuarioId(),
                    e.getClass().getSimpleName());
            return false;
        }
    }
}
