package com.sgl.service.alertas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sgl.model.enums.TipoAlertaManutencao;
import com.sgl.model.enums.TipoManutencao;

class TextoAlertaManutencaoTest {

    private ItemAlerta item(TipoManutencao tipo, long dias, TipoAlertaManutencao marco) {
        return new ItemAlerta(UUID.randomUUID(), UUID.randomUUID(), "Autoclave", "Lab. Solos", tipo,
                LocalDate.of(2026, 11, 16), dias, marco);
    }

    @Test
    void atrasadaNoPlural() {
        assertEquals("Calibração atrasada há 15 dias",
                TextoAlertaManutencao.titulo(item(TipoManutencao.CALIBRACAO, -15, TipoAlertaManutencao.ESCALONAMENTO)));
    }

    @Test
    void atrasadaNoSingular() {
        assertEquals("Preventiva atrasada há 1 dia",
                TextoAlertaManutencao.titulo(item(TipoManutencao.PREVENTIVA, -1, TipoAlertaManutencao.ATRASO)));
    }

    @Test
    void venceEmDias() {
        assertEquals("Preventiva vence em 7 dias",
                TextoAlertaManutencao.titulo(item(TipoManutencao.PREVENTIVA, 7, TipoAlertaManutencao.D7)));
        assertEquals("Verificação vence em 1 dia",
                TextoAlertaManutencao.titulo(item(TipoManutencao.VERIFICACAO, 1, TipoAlertaManutencao.D7)));
    }

    @Test
    void venceHoje() {
        assertEquals("Preventiva vence hoje",
                TextoAlertaManutencao.titulo(item(TipoManutencao.PREVENTIVA, 0, TipoAlertaManutencao.D0)));
    }

    @Test
    void itemAindaPendenteSemMarcoUsaOsDias() {
        assertEquals("Corretiva vence em 22 dias",
                TextoAlertaManutencao.titulo(item(TipoManutencao.CORRETIVA, 22, null)));
    }

    @Test
    void mensagemTemEquipamentoLaboratorioEData() {
        assertEquals("Autoclave · Lab. Solos · prevista 16/11/2026",
                TextoAlertaManutencao.mensagem(item(TipoManutencao.PREVENTIVA, -15, TipoAlertaManutencao.ATRASO)));
    }

    @Test
    void mensagemRespeitaOLimiteDaColuna() {
        ItemAlerta longo = new ItemAlerta(UUID.randomUUID(), UUID.randomUUID(), "E".repeat(150), "L".repeat(400),
                TipoManutencao.PREVENTIVA, LocalDate.of(2026, 11, 16), 3, TipoAlertaManutencao.D7);
        assertTrue(TextoAlertaManutencao.mensagem(longo).length() <= 500);
    }
}
