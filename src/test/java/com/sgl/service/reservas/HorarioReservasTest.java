package com.sgl.service.reservas;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.sgl.exception.BusinessRuleException;

/**
 * Regras de horário das reservas com os turnos padrão (07:30–12:00 e 13:30–17:00, seg–sex, 30 dias).
 * "Agora" fixo: quarta-feira, 02/12/2026, 09:00.
 */
class HorarioReservasTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 2, 9, 0);
    private static final String FORA = "Horário fora do funcionamento dos laboratórios.";
    private final HorarioReservas horario = new HorarioReservas("07:30-12:00,13:30-17:00", "MON-FRI", 30);

    private static LocalDateTime t(String iso) {
        return LocalDateTime.parse(iso);
    }

    private void aceita(String inicio, String fim) {
        assertDoesNotThrow(() -> horario.validar(t(inicio), t(fim), AGORA));
    }

    private void recusa(String inicio, String fim, String mensagem) {
        BusinessRuleException erro = assertThrows(BusinessRuleException.class,
                () -> horario.validar(t(inicio), t(fim), AGORA));
        assertEquals(mensagem, erro.getMessage());
    }

    @Test
    void aceitaUmBlocoDaManha() {
        aceita("2026-12-03T07:30", "2026-12-03T08:00");
    }

    @Test
    void aceitaAtravessarOAlmoco() {
        aceita("2026-12-03T11:30", "2026-12-03T15:00");
    }

    @Test
    void recusaComecoNoAlmoco() {
        recusa("2026-12-03T12:00", "2026-12-03T13:30", FORA);
    }

    @Test
    void recusaFimNoMeioDoBloco() {
        recusa("2026-12-03T08:00", "2026-12-03T08:15", FORA);
    }

    @Test
    void recusaAntesDas0730EDepoisDas17() {
        recusa("2026-12-03T07:00", "2026-12-03T07:30", FORA);
        recusa("2026-12-03T16:30", "2026-12-03T17:30", FORA);
    }

    @Test
    void recusaSabado() {
        recusa("2026-12-05T08:00", "2026-12-05T08:30", FORA);
    }

    @Test
    void recusaDiasDiferentes() {
        recusa("2026-12-03T16:30", "2026-12-04T08:00", FORA);
    }

    @Test
    void recusaFimAntesDoInicio() {
        recusa("2026-12-03T09:00", "2026-12-03T08:30", FORA);
    }

    @Test
    void recusaPassadoEAlemDe30Dias() {
        recusa("2026-12-02T08:00", "2026-12-02T08:30", "Escolha um horário futuro, até 30 dias à frente.");
        // 30 dias depois de 02/12/2026 é 01/01/2027 (sexta): vale; segunda 04/01 já passa da janela.
        aceita("2027-01-01T08:00", "2027-01-01T08:30");
        recusa("2027-01-04T08:00", "2027-01-04T08:30", "Escolha um horário futuro, até 30 dias à frente.");
    }

    @Test
    void padraoSemConfiguracaoEh30Dias() {
        assertEquals(30, HorarioReservas.ANTECEDENCIA_PADRAO);
    }

    @Test
    void turnosVemDaConfiguracao() {
        HorarioReservas curto = new HorarioReservas("08:00-10:00", "MON-FRI", 60);
        assertDoesNotThrow(() -> curto.validar(t("2026-12-03T08:00"), t("2026-12-03T10:00"), AGORA));
        assertThrows(BusinessRuleException.class, () -> curto.validar(t("2026-12-03T10:00"), t("2026-12-03T10:30"), AGORA));
        assertEquals(1, curto.turnos().size());
    }
}
