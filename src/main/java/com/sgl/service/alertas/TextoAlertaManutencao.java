package com.sgl.service.alertas;

import java.time.format.DateTimeFormatter;

import com.sgl.model.enums.TipoManutencao;

/** Ready-to-display Portuguese texts of a maintenance alert (bell title/message). */
public final class TextoAlertaManutencao {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    // Column limits of notificacoes.titulo / notificacoes.mensagem.
    private static final int MAX_TITULO = 150;
    private static final int MAX_MENSAGEM = 500;

    private TextoAlertaManutencao() {
    }

    /** E.g. "Calibração atrasada há 15 dias", "Preventiva vence em 7 dias", "Preventiva vence hoje". */
    public static String titulo(ItemAlerta item) {
        String tipo = rotulo(item.tipo());
        long dias = item.dias();
        String texto;
        if (dias < 0) {
            texto = tipo + " atrasada há " + quantidadeDeDias(-dias);
        } else if (dias == 0) {
            texto = tipo + " vence hoje";
        } else {
            texto = tipo + " vence em " + quantidadeDeDias(dias);
        }
        return limitar(texto, MAX_TITULO);
    }

    /** E.g. "Autoclave · Lab. Solos · prevista 16/11/2026". */
    public static String mensagem(ItemAlerta item) {
        String texto = item.equipamentoNome() + " · " + item.laboratorioNome() + " · prevista "
                + DATA.format(item.dataPrevista());
        return limitar(texto, MAX_MENSAGEM);
    }

    public static String rotulo(TipoManutencao tipo) {
        return switch (tipo) {
            case PREVENTIVA -> "Preventiva";
            case CORRETIVA -> "Corretiva";
            case CALIBRACAO -> "Calibração";
            case VERIFICACAO -> "Verificação";
        };
    }

    private static String quantidadeDeDias(long dias) {
        return dias + (dias == 1 ? " dia" : " dias");
    }

    private static String limitar(String texto, int max) {
        return texto.length() <= max ? texto : texto.substring(0, max - 1) + "…";
    }
}
