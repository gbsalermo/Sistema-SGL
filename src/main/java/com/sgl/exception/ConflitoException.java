package com.sgl.exception;

/**
 * Regra de negócio violada por um conflito com o estado atual (ex.: horário que outra pessoa
 * acabou de reservar). Responde 409, para a tela saber que deve recarregar os dados.
 */
public class ConflitoException extends BusinessRuleException {

    public ConflitoException(String message) {
        super(message);
    }
}
