package com.sgl.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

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
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.service.NotificacaoService;

/** Web slice of {@link NotificacaoController}: routing and serialization only (service mocked). */
@WebMvcTest(NotificacaoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class NotificacaoControllerTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificacaoService service;

    @Test
    void contagemRetornaJson() throws Exception {
        when(service.contarNaoLidas()).thenReturn(3L);

        mockMvc.perform(get("/api/v1/notificacoes/contagem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.naoLidas").value(3));
    }

    @Test
    void leituraRetorna204() throws Exception {
        mockMvc.perform(post("/api/v1/notificacoes/" + ID + "/leitura"))
                .andExpect(status().isNoContent());

        verify(service).marcarComoLida(ID);
    }

    @Test
    void leituraDeNotificacaoAlheiaRetorna404() throws Exception {
        doThrow(new ResourceNotFoundException("Notificação não encontrada.")).when(service).marcarComoLida(ID);

        mockMvc.perform(post("/api/v1/notificacoes/" + ID + "/leitura"))
                .andExpect(status().isNotFound());
    }

    @Test
    void leituraDeTodasRetornaQuantidade() throws Exception {
        when(service.marcarTodasComoLidas()).thenReturn(4);

        mockMvc.perform(post("/api/v1/notificacoes/leitura"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marcadas").value(4));
    }
}
