package com.sgl.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sgl.config.SecurityConfig;
import com.sgl.dto.response.PlanoManutencaoResponseDTO;
import com.sgl.service.PlanoManutencaoService;

/**
 * Teste de fatia web de {@link PlanoManutencaoController}: roteamento, serialização e validação.
 * A regra de negócio é coberta em PlanoManutencaoServiceTest (service mockado).
 */
@WebMvcTest(PlanoManutencaoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class PlanoManutencaoControllerTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }

    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID PLANO_ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final String URL = "/api/v1/equipamentos/" + EQUIP_ID + "/planos-manutencao";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlanoManutencaoService planoService;

    private String json(String tipo, int periodicidade, LocalDate primeira) {
        return "{" + (tipo == null ? "" : "\"tipo\":\"" + tipo + "\",")
                + "\"periodicidadeMeses\":" + periodicidade
                + ",\"primeiraDataPrevista\":\"" + primeira + "\"}";
    }

    @Test
    void postSemTipoRetorna400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content(json(null, 12, LocalDate.now().plusDays(5))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void periodicidadeZeroRetorna400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content(json("PREVENTIVA", 0, LocalDate.now().plusDays(5))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void primeiraDataNoPassadoRetorna400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content(json("PREVENTIVA", 12, LocalDate.now().minusDays(1))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postValidoRetorna201() throws Exception {
        PlanoManutencaoResponseDTO resposta = new PlanoManutencaoResponseDTO();
        resposta.setId(PLANO_ID);
        when(planoService.criar(eq(EQUIP_ID), any())).thenReturn(resposta);

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content(json("CALIBRACAO", 12, LocalDate.now().plusDays(5))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(PLANO_ID.toString()));
    }
}
