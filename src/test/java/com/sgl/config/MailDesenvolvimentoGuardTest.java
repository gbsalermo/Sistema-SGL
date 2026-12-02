package com.sgl.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MailDesenvolvimentoGuardTest {

    private static MailDesenvolvimentoGuard guard(boolean enabled, boolean real, String host) {
        return new MailDesenvolvimentoGuard(new SglMailProperties(enabled, "a@b.c", "x", real), host);
    }

    @Test
    void hostNaoLocalSemPermissaoRecusa() {
        assertThatThrownBy(() -> guard(true, false, "piata.cnpmf.embrapa.br").validar())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SGL_MAIL_SMTP_REAL_PERMITIDO");
    }

    @Test
    void hostNaoLocalComPermissaoAceita() {
        assertThatCode(() -> guard(true, true, "piata.cnpmf.embrapa.br").validar()).doesNotThrowAnyException();
    }

    @Test
    void hostLocalAceita() {
        for (String host : new String[] {"localhost", "127.0.0.1", "::1", "[::1]", "mailpit", " MailPit "}) {
            assertThatCode(() -> guard(true, false, host).validar()).doesNotThrowAnyException();
        }
    }

    @Test
    void desligadoNaoValida() {
        assertThatCode(() -> guard(false, false, "piata.cnpmf.embrapa.br").validar()).doesNotThrowAnyException();
    }
}
