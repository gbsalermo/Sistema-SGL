package com.sgl.controller;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sgl.config.SecurityConfig;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.security.AuthenticatedUser;
import com.sgl.security.SessaoDeTeste;
import com.sgl.service.alertas.AlertaManutencaoRotina;
import com.sgl.service.alertas.ResultadoRotinaAlertas;

/** Web slice of {@link AlertaManutencaoAdminController}: routing, serialization and the role check. */
@WebMvcTest(AlertaManutencaoAdminController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class AlertaManutencaoAdminControllerTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }

    private static final String URL = "/api/v1/admin/alertas-manutencao/execucao";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AlertaManutencaoRotina rotina;

    @AfterEach
    void sair() {
        SessaoDeTeste.sair();
    }

    private static void entrarComo(PapelSistema papel) {
        SessaoDeTeste.entrar(new AuthenticatedUser(UUID.randomUUID(), Set.of(papel), null, Set.of(),
                SituacaoUsuario.ATIVO, null));
    }

    @Test
    void administradorGeralExecuta() throws Exception {
        entrarComo(PapelSistema.ADMINISTRADOR_GERAL);
        when(rotina.executar()).thenReturn(new ResultadoRotinaAlertas(3, 2));

        mockMvc.perform(post(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destinatarios").value(3))
                .andExpect(jsonPath("$.emailsEnviados").value(2));
    }

    @Test
    void administradorLocalRecebe403() throws Exception {
        entrarComo(PapelSistema.ADMINISTRADOR_LOCAL);

        mockMvc.perform(post(URL)).andExpect(status().isForbidden());

        verify(rotina, never()).executar();
    }
}
