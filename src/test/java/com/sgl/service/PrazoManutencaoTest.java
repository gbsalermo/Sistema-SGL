package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;

/** Testes puros (sem Spring) das regras de prazo das manutenções. */
class PrazoManutencaoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 30);

    @Test
    void hojeUsaFusoDeSaoPaulo() {
        // 01h30 UTC de 01/12 ainda é 30/11 em São Paulo (UTC-3).
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T01:30:00Z"), ZoneOffset.UTC);
        assertEquals(HOJE, PrazoManutencao.hoje(clock));
    }

    @Test
    void dataPrevistaHojeEhProxima() {
        assertEquals(SituacaoPrazo.PROXIMA,
                PrazoManutencao.calcular(StatusManutencao.AGENDADA, HOJE, 30, HOJE));
    }

    @Test
    void limiteDaAntecedenciaEhProxima() {
        assertEquals(SituacaoPrazo.PROXIMA,
                PrazoManutencao.calcular(StatusManutencao.AGENDADA, HOJE.plusDays(30), 30, HOJE));
    }

    @Test
    void umDiaAlemDaAntecedenciaEhNoPrazo() {
        assertEquals(SituacaoPrazo.NO_PRAZO,
                PrazoManutencao.calcular(StatusManutencao.AGENDADA, HOJE.plusDays(31), 30, HOJE));
    }

    @Test
    void ontemEhAtrasada() {
        assertEquals(SituacaoPrazo.ATRASADA,
                PrazoManutencao.calcular(StatusManutencao.AGENDADA, HOJE.minusDays(1), 30, HOJE));
    }

    @Test
    void abertaComDataPassadaEhAtrasada() {
        assertEquals(SituacaoPrazo.ATRASADA,
                PrazoManutencao.calcular(StatusManutencao.ABERTA, HOJE.minusDays(5), 30, HOJE));
    }

    @Test
    void concluidaNaoTemPrazo() {
        assertNull(PrazoManutencao.calcular(StatusManutencao.CONCLUIDA, HOJE.minusDays(5), 30, HOJE));
    }

    @Test
    void semDataPrevistaNaoTemPrazo() {
        assertNull(PrazoManutencao.calcular(StatusManutencao.AGENDADA, null, 30, HOJE));
    }

    @Test
    void piorEscolheAtrasada() {
        assertEquals(SituacaoPrazo.ATRASADA, PrazoManutencao.pior(SituacaoPrazo.PROXIMA, SituacaoPrazo.ATRASADA));
        assertEquals(SituacaoPrazo.ATRASADA, PrazoManutencao.pior(SituacaoPrazo.ATRASADA, null));
        assertEquals(SituacaoPrazo.PROXIMA, PrazoManutencao.pior(SituacaoPrazo.NO_PRAZO, SituacaoPrazo.PROXIMA));
        assertEquals(SituacaoPrazo.NO_PRAZO, PrazoManutencao.pior(null, SituacaoPrazo.NO_PRAZO));
        assertNull(PrazoManutencao.pior(null, null));
    }
}
