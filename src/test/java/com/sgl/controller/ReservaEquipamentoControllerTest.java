package com.sgl.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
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
import com.sgl.dto.response.ReservaResponseDTO;
import com.sgl.exception.ConflitoException;
import com.sgl.service.reservas.ReservaEquipamentoService;

/** Fatia web de {@link ReservaEquipamentoController}: rotas, datas e códigos de resposta. */
@WebMvcTest(ReservaEquipamentoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class ReservaEquipamentoControllerTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }

    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ReservaEquipamentoService reservaService;

    private static final String CORPO = "{\"inicio\":\"2026-12-03T11:30:00\",\"fim\":\"2026-12-03T15:00:00\",\"observacao\":\"amostras\"}";

    @Test
    void postReservaRetorna201() throws Exception {
        when(reservaService.reservar(eq(EQUIP_ID), any())).thenReturn(new ReservaResponseDTO(UUID.randomUUID(), EQUIP_ID,
                "Espectro", "Lab", LocalDateTime.parse("2026-12-03T11:30"), LocalDateTime.parse("2026-12-03T15:00"),
                "Ana", true, true, "amostras", false));

        mockMvc.perform(post("/api/v1/equipamentos/" + EQUIP_ID + "/reservas").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inicio").value("2026-12-03T11:30:00"));
    }

    @Test
    void conflitoRetorna409ComMensagem() throws Exception {
        when(reservaService.reservar(eq(EQUIP_ID), any()))
                .thenThrow(new ConflitoException("Este horário acabou de ser reservado. Atualize a agenda."));

        mockMvc.perform(post("/api/v1/equipamentos/" + EQUIP_ID + "/reservas").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Este horário acabou de ser reservado. Atualize a agenda."));
    }

    @Test
    void datasDaAgendaEmIso() throws Exception {
        mockMvc.perform(get("/api/v1/equipamentos/" + EQUIP_ID + "/agenda").param("de", "2026-11-30").param("ate", "2026-12-04"))
                .andExpect(status().isOk());
        verify(reservaService).agenda(EQUIP_ID, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 4));

        mockMvc.perform(get("/api/v1/equipamentos/" + EQUIP_ID + "/agenda").param("de", "30/11/2026").param("ate", "2026-12-04"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reservaSemInicioRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/equipamentos/" + EQUIP_ID + "/reservas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fim\":\"2026-12-03T15:00:00\"}"))
                .andExpect(status().isBadRequest());
    }
}
