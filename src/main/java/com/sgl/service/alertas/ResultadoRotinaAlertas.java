package com.sgl.service.alertas;

/** Outcome of one run: people alerted today and how many of them actually got an e-mail. */
public record ResultadoRotinaAlertas(int destinatarios, int emailsEnviados) {
}
