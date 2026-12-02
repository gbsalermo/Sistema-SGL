package com.sgl.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.springframework.http.MediaType;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Writes the security layer's error bodies. They are produced before the DispatcherServlet, so
 * RestExceptionHandler cannot shape them; the frontend routes on {@code codigo}.
 *
 * <p>O corpo também leva {@code message}, o mesmo campo das demais respostas de erro da API
 * ({@code ApiError}). Sem ele, as telas só tinham o texto genérico ("Não foi possível concluir a
 * manutenção.") e a pessoa não sabia que o motivo era falta de permissão.
 */
public final class SecurityErrorWriter {

    public static final String NAO_AUTENTICADO = "NAO_AUTENTICADO";
    public static final String USUARIO_PENDENTE = "USUARIO_PENDENTE";
    public static final String UNIDADE_NAO_PERMITIDA = "UNIDADE_NAO_PERMITIDA";
    public static final String ACESSO_NEGADO = "ACESSO_NEGADO";

    // Mensagem que a tela mostra para cada código. Textos fixos e sem aspas ou barras: por isso
    // podem ir direto no JSON montado à mão abaixo, sem precisar de escape.
    private static final Map<String, String> MENSAGENS = Map.of(
            NAO_AUTENTICADO, "Sua sessão expirou ou não foi iniciada. Entre novamente.",
            USUARIO_PENDENTE, "Seu cadastro ainda aguarda aprovação.",
            UNIDADE_NAO_PERMITIDA, "Você não tem acesso a esta unidade.",
            ACESSO_NEGADO, "Você não tem permissão para fazer esta operação.");

    private SecurityErrorWriter() {
    }

    /** Mensagem amigável do código (pública para os testes conferirem o texto). */
    public static String mensagem(String codigo) {
        return MENSAGENS.getOrDefault(codigo, "Acesso negado.");
    }

    public static void write(HttpServletResponse response, int status, String codigo) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        // codigo is always one of the constants above and the messages are fixed texts without
        // quotes or backslashes, so no JSON escaping is needed.
        response.getWriter().write("{\"codigo\":\"" + codigo + "\",\"message\":\"" + mensagem(codigo) + "\"}");
    }
}
