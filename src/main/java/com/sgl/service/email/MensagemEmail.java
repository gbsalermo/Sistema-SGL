package com.sgl.service.email;

/** A ready-to-send e-mail: {@code html} and {@code texto} are the two alternative bodies (without footer). */
public record MensagemEmail(String para, String assunto, String html, String texto) {
}
