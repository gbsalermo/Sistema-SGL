package com.sgl.service.alertas;

import static com.sgl.model.enums.TipoAlertaManutencao.ATRASO;
import static com.sgl.model.enums.TipoAlertaManutencao.D0;
import static com.sgl.model.enums.TipoAlertaManutencao.D7;
import static com.sgl.model.enums.TipoAlertaManutencao.ESCALONAMENTO;
import static com.sgl.model.enums.TipoAlertaManutencao.JANELA;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MarcosAlertaManutencaoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 1);

    private static List<MarcoAlerta> com(int dias, int antecedencia) {
        return MarcosAlertaManutencao.doDia(HOJE.plusDays(dias), antecedencia, HOJE);
    }

    private static List<MarcoAlerta> com(int dias) {
        return com(dias, 30);
    }

    @Test
    void beyondWindowHasNoMilestone() {
        assertThat(com(31)).isEmpty();
    }

    @Test
    void windowEdges() {
        assertThat(com(30)).containsExactly(new MarcoAlerta(JANELA, 0));
        assertThat(com(8)).containsExactly(new MarcoAlerta(JANELA, 0));
    }

    @Test
    void sevenDaysBefore() {
        assertThat(com(7)).containsExactly(new MarcoAlerta(D7, 0));
        assertThat(com(1)).containsExactly(new MarcoAlerta(D7, 0));
    }

    @Test
    void dueToday() {
        assertThat(com(0)).containsExactly(new MarcoAlerta(D0, 0));
    }

    @Test
    void overdueWeeks() {
        assertThat(com(-1)).containsExactly(new MarcoAlerta(ATRASO, 0));
        assertThat(com(-6)).containsExactly(new MarcoAlerta(ATRASO, 0));
        assertThat(com(-7)).containsExactly(new MarcoAlerta(ATRASO, 1));
        assertThat(com(-14)).containsExactly(new MarcoAlerta(ATRASO, 2));
    }

    @Test
    void escalatesFromFifteenDaysOverdue() {
        assertThat(com(-15)).containsExactly(new MarcoAlerta(ATRASO, 2), new MarcoAlerta(ESCALONAMENTO, 0));
    }

    @Test
    void shortAntecedenceOnlyRemovesTheWindow() {
        assertThat(com(6, 5)).containsExactly(new MarcoAlerta(D7, 0));
        assertThat(com(5, 5)).containsExactly(new MarcoAlerta(D7, 0));
        assertThat(com(8, 5)).isEmpty();
    }

    @Test
    void keysAreStable() {
        assertThat(new MarcoAlerta(ATRASO, 2).chave()).isEqualTo("ATRASO_SEMANA_2");
        assertThat(new MarcoAlerta(D7, 0).chave()).isEqualTo("D7");
    }
}
