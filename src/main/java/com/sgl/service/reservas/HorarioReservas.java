package com.sgl.service.reservas;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.sgl.exception.BusinessRuleException;

/**
 * Horário de funcionamento para reservas: turnos do dia (ex.: 07:30–12:00 e 13:30–17:00), dias da
 * semana e antecedência máxima. Vale para todos os laboratórios (configuração da API).
 *
 * <p>Uma reserva começa no início de um bloco de 30 min de algum turno e termina no fim de um bloco
 * de algum turno do MESMO dia. Pode atravessar o intervalo entre turnos (o almoço) e continua sendo
 * uma reserva só: 11:30–15:00 é válida.
 */
@Component
public class HorarioReservas {

    public static final int MINUTOS_BLOCO = 30;
    /** Reservas só até 30 dias à frente (decisão do usuário, 02/12/2026). */
    public static final int ANTECEDENCIA_PADRAO = 30;
    static final String FORA = "Horário fora do funcionamento dos laboratórios.";
    static final String JANELA = "Escolha um horário futuro, até %d dias à frente.";

    /** Um turno de funcionamento, ex.: 07:30–12:00. */
    public record Turno(LocalTime inicio, LocalTime fim) {
        @Override
        public String toString() {
            return inicio + "-" + fim;
        }
    }

    private final List<Turno> turnos;
    private final Set<DayOfWeek> dias;
    private final int diasAntecedencia;

    public HorarioReservas(
            @Value("${sgl.reservas.turnos:07:30-12:00,13:30-17:00}") String turnos,
            @Value("${sgl.reservas.dias:MON-FRI}") String dias,
            @Value("${sgl.reservas.dias-antecedencia:" + ANTECEDENCIA_PADRAO + "}") int diasAntecedencia) {
        this.turnos = lerTurnos(turnos);
        this.dias = lerDias(dias);
        this.diasAntecedencia = diasAntecedencia;
    }

    public List<Turno> turnos() {
        return turnos;
    }

    public Set<DayOfWeek> dias() {
        return Collections.unmodifiableSet(dias);
    }

    public int diasAntecedencia() {
        return diasAntecedencia;
    }

    /** Confere se [inicio, fim) é um intervalo reservável; lança 400 com a mensagem certa se não for. */
    public void validar(LocalDateTime inicio, LocalDateTime fim, LocalDateTime agora) {
        if (inicio == null || fim == null || !fim.isAfter(inicio)
                || !inicio.toLocalDate().equals(fim.toLocalDate())
                || !dias.contains(inicio.getDayOfWeek())
                || !ehInicioDeBloco(inicio.toLocalTime()) || !ehFimDeBloco(fim.toLocalTime())) {
            throw new BusinessRuleException(FORA);
        }
        if (!inicio.isAfter(agora) || inicio.toLocalDate().isAfter(agora.toLocalDate().plusDays(diasAntecedencia))) {
            throw new BusinessRuleException(String.format(JANELA, diasAntecedencia));
        }
    }

    private boolean ehInicioDeBloco(LocalTime hora) {
        return turnos.stream().anyMatch(t -> !hora.isBefore(t.inicio()) && hora.isBefore(t.fim())
                && ChronoUnit.MINUTES.between(t.inicio(), hora) % MINUTOS_BLOCO == 0);
    }

    private boolean ehFimDeBloco(LocalTime hora) {
        return turnos.stream().anyMatch(t -> hora.isAfter(t.inicio()) && !hora.isAfter(t.fim())
                && ChronoUnit.MINUTES.between(t.inicio(), hora) % MINUTOS_BLOCO == 0);
    }

    /** "07:30-12:00,13:30-17:00" → turnos em ordem. Configuração inválida derruba a inicialização. */
    private static List<Turno> lerTurnos(String texto) {
        List<Turno> lista = new ArrayList<>();
        for (String parte : texto.split(",")) {
            String[] ab = parte.trim().split("-");
            Turno t = new Turno(LocalTime.parse(ab[0].trim()), LocalTime.parse(ab[1].trim()));
            if (!t.fim().isAfter(t.inicio())
                    || ChronoUnit.MINUTES.between(t.inicio(), t.fim()) % MINUTOS_BLOCO != 0) {
                throw new IllegalStateException("sgl.reservas.turnos inválido: " + parte);
            }
            lista.add(t);
        }
        lista.sort((a, b) -> a.inicio().compareTo(b.inicio()));
        return List.copyOf(lista);
    }

    /** "MON-FRI" ou "MON,WED,FRI". */
    private static Set<DayOfWeek> lerDias(String texto) {
        Set<DayOfWeek> conjunto = EnumSet.noneOf(DayOfWeek.class);
        for (String parte : texto.split(",")) {
            String p = parte.trim().toUpperCase();
            if (p.contains("-")) {
                DayOfWeek de = dia(p.split("-")[0]);
                DayOfWeek ate = dia(p.split("-")[1]);
                for (int i = de.getValue(); i <= ate.getValue(); i++) {
                    conjunto.add(DayOfWeek.of(i));
                }
            } else {
                conjunto.add(dia(p));
            }
        }
        return conjunto;
    }

    private static DayOfWeek dia(String abreviado) {
        for (DayOfWeek d : DayOfWeek.values()) {
            if (d.name().startsWith(abreviado.trim())) {
                return d;
            }
        }
        throw new IllegalStateException("sgl.reservas.dias inválido: " + abreviado);
    }
}
