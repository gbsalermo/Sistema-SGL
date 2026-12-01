package com.sgl.service.alertas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.config.CronTask;
import org.springframework.test.context.ActiveProfiles;

import com.sgl.corporate.CorporateGatewayTestConfig;

/** A blank SGL_ALERTAS_CRON (e.g. an empty env line) must fall back to the default schedule. */
@SpringBootTest(properties = {"sgl.alertas.agendamento-ativo=true", "sgl.alertas.cron= "})
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
class AlertaManutencaoSchedulerCronTest {

    @Autowired
    private ScheduledAnnotationBeanPostProcessor processor;

    @Test
    void cronEmBrancoUsaOPadraoDas7h() {
        List<String> expressoes = processor.getScheduledTasks().stream()
                .filter(t -> t.getTask() instanceof CronTask)
                .map(t -> ((CronTask) t.getTask()).getExpression())
                .toList();

        assertThat(expressoes).contains("0 0 7 * * *");
    }
}
