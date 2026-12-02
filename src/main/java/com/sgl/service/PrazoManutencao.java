package com.sgl.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;

/**
 * Regras puras de prazo das manutenções (sem Spring, só métodos estáticos).
 * Ficam aqui para serem testadas sem banco e reaproveitadas pela agenda e pelo painel.
 */
public final class PrazoManutencao {

    /** Antecedência usada em manutenções avulsas (sem plano). */
    public static final int ANTECEDENCIA_PADRAO_DIAS = 30;

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    private PrazoManutencao() {
    }

    /** "Hoje" no fuso de São Paulo, mesmo que o servidor rode em UTC. */
    public static LocalDate hoje(Clock clock) {
        return LocalDate.now(clock.withZone(SAO_PAULO));
    }

    /**
     * Situação do prazo; null quando não se aplica (status diferente de AGENDADA/ABERTA
     * ou sem data prevista). Data prevista igual a hoje ainda não é atraso.
     */
    public static SituacaoPrazo calcular(StatusManutencao status, LocalDate dataPrevista,
            int antecedenciaDias, LocalDate hoje) {
        if ((status != StatusManutencao.AGENDADA && status != StatusManutencao.ABERTA) || dataPrevista == null) {
            return null;
        }
        if (dataPrevista.isBefore(hoje)) {
            return SituacaoPrazo.ATRASADA;
        }
        if (!dataPrevista.isAfter(hoje.plusDays(antecedenciaDias))) {
            return SituacaoPrazo.PROXIMA;
        }
        return SituacaoPrazo.NO_PRAZO;
    }

    /** Antecedência do plano da manutenção, ou o padrão quando é avulsa. */
    public static int antecedenciaDe(ManutencaoEquipamento m) {
        if (m.getPlano() == null || m.getPlano().getAntecedenciaAvisoDias() == null) {
            return ANTECEDENCIA_PADRAO_DIAS;
        }
        return m.getPlano().getAntecedenciaAvisoDias();
    }

    /** O pior de dois prazos: ATRASADA > PROXIMA > NO_PRAZO > null. */
    public static SituacaoPrazo pior(SituacaoPrazo a, SituacaoPrazo b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        // A ordem do enum já é da menos para a mais grave.
        return a.compareTo(b) >= 0 ? a : b;
    }
}
