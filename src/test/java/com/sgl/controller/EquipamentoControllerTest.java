package com.sgl.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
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
import com.sgl.dto.response.EquipamentoResponseDTO;
import com.sgl.service.EquipamentoService;

/**
 * Teste de fatia web de {@link EquipamentoController}: só roteamento, serialização e
 * validação. A regra de negócio é coberta em EquipamentoServiceTest (service mockado).
 */
@WebMvcTest(EquipamentoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class EquipamentoControllerTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }

    private static final String BASE_URL = "/api/v1/equipamentos";
    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID LAB_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EquipamentoService equipamentoService;

    private EquipamentoResponseDTO resposta() {
        EquipamentoResponseDTO dto = new EquipamentoResponseDTO();
        dto.setId(EQUIP_ID);
        dto.setLaboratorioId(LAB_ID);
        dto.setNome("Balança");
        return dto;
    }

    @Test
    void postSemNomeRetorna400() throws Exception {
        mockMvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"laboratorioId\":\"" + LAB_ID + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postValidoRetorna201ComId() throws Exception {
        when(equipamentoService.criar(any())).thenReturn(resposta());

        mockMvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"laboratorioId\":\"" + LAB_ID + "\",\"nome\":\"Balança\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(EQUIP_ID.toString()));
    }

    @Test
    void getPorLaboratorioRetorna200() throws Exception {
        when(equipamentoService.listarPorLaboratorio(LAB_ID)).thenReturn(List.of(resposta()));

        mockMvc.perform(get(BASE_URL).param("laboratorioId", LAB_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Balança"));
    }

    @Test
    void baixaSemMotivoRetorna400() throws Exception {
        mockMvc.perform(post(BASE_URL + "/" + EQUIP_ID + "/baixa").contentType(MediaType.APPLICATION_JSON)
                .content("{\"dataBaixa\":\"2026-01-10\"}"))
                .andExpect(status().isBadRequest());
    }
}
