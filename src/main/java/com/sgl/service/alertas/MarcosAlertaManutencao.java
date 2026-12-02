package com.sgl.service.alertas;

import com.sgl.model.enums.TipoAlertaManutencao;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Pure calculator of the alert milestones a pending maintenance is at on a given day. */
public final class MarcosAlertaManutencao {

    private static final int DIAS_POR_SEMANA = 7;
    private static final int DIAS_D7 = DIAS_POR_SEMANA;
    private static final int ATRASO_ESCALONAMENTO = 15;

    private MarcosAlertaManutencao() {
    }

    /** Returns the responsible person's milestone (if any) followed by ESCALONAMENTO when due. */
    public static List<MarcoAlerta> doDia(LocalDate dataPrevista, int antecedenciaDias, LocalDate hoje) {
        long dias = ChronoUnit.DAYS.between(hoje, dataPrevista);
        List<MarcoAlerta> marcos = new ArrayList<>();
        if (dias > DIAS_D7 && dias <= antecedenciaDias) {
            marcos.add(new MarcoAlerta(TipoAlertaManutencao.JANELA, 0));
        } else if (dias > 0 && dias <= DIAS_D7) {
            // D7 is independent of the lead time: a short lead time only removes JANELA
            marcos.add(new MarcoAlerta(TipoAlertaManutencao.D7, 0));
        } else if (dias == 0) {
            marcos.add(new MarcoAlerta(TipoAlertaManutencao.D0, 0));
        } else if (dias < 0) {
            long atraso = -dias;
            marcos.add(new MarcoAlerta(TipoAlertaManutencao.ATRASO, (int) (atraso / DIAS_POR_SEMANA)));
            if (atraso >= ATRASO_ESCALONAMENTO) {
                marcos.add(new MarcoAlerta(TipoAlertaManutencao.ESCALONAMENTO, 0));
            }
        }
        return marcos;
    }
}
