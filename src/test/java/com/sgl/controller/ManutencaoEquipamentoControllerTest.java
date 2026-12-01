package com.sgl.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sgl.config.SecurityConfig;
import com.sgl.dto.response.ManutencaoEquipamentoResponseDTO;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.dto.response.PainelManutencoesResponseDTO;
import com.sgl.service.ManutencaoEquipamentoService;
import com.sgl.service.PainelManutencaoService;

/**
 * Teste de fatia web de {@link ManutencaoEquipamentoController}: só roteamento, serialização e
 * validação. A regra de negócio é coberta em ManutencaoEquipamentoServiceTest (service mockado).
 */
@WebMvcTest(ManutencaoEquipamentoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class ManutencaoEquipamentoControllerTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }

    private static final UUID EQUIP_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID MANUT_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final String URL_MANUTENCOES = "/api/v1/equipamentos/" + EQUIP_ID + "/manutencoes";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ManutencaoEquipamentoService manutencaoService;

    @MockitoBean
    private PainelManutencaoService painelService;

    @Test
    void postSemTipoRetorna400() throws Exception {
        mockMvc.perform(post(URL_MANUTENCOES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"dataAbertura\":\"2026-01-10\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postComCustoNegativoRetorna400() throws Exception {
        mockMvc.perform(post(URL_MANUTENCOES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"CORRETIVA\",\"dataAbertura\":\"2026-01-10\",\"custo\":-1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postValidoRetorna201() throws Exception {
        ManutencaoEquipamentoResponseDTO resposta = new ManutencaoEquipamentoResponseDTO();
        resposta.setId(MANUT_ID);
        when(manutencaoService.registrar(eq(EQUIP_ID), any())).thenReturn(resposta);

        mockMvc.perform(post(URL_MANUTENCOES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"CORRETIVA\",\"dataAbertura\":\"2026-01-10\",\"equipamentoParado\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(MANUT_ID.toString()));
    }

    @Test
    void conclusaoValidaRetorna200() throws Exception {
        ManutencaoEquipamentoResponseDTO resposta = new ManutencaoEquipamentoResponseDTO();
        resposta.setId(MANUT_ID);
        resposta.setStatus(StatusManutencao.CONCLUIDA);
        when(manutencaoService.concluir(eq(MANUT_ID), any())).thenReturn(resposta);

        mockMvc.perform(post("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/conclusao")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dataConclusao\":\"2026-01-12\",\"servicoRealizado\":\"Troca da placa\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDA"));
    }

    @Test
    void conclusaoSemServicoRealizadoRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/conclusao")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dataConclusao\":\"2026-01-12\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void conclusaoComDataFuturaRetorna400() throws Exception {
        String amanha = java.time.LocalDate.now().plusDays(1).toString();
        mockMvc.perform(post("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/conclusao")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dataConclusao\":\"" + amanha + "\",\"servicoRealizado\":\"Troca\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelamentoSemMotivoRetorna400() throws Exception {
        mockMvc.perform(post("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/cancelamento")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelamentoConcorrenteRetorna409() throws Exception {
        when(manutencaoService.cancelar(eq(MANUT_ID), any()))
                .thenThrow(new ObjectOptimisticLockingFailureException(ManutencaoEquipamento.class, 1L));

        mockMvc.perform(post("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/cancelamento")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\":\"Substituído\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Este registro foi alterado por outra pessoa. Recarregue a página e tente de novo."));
    }

    @Test
    void agendamentoComDataPrevistaPassadaRetorna400() throws Exception {
        String ontem = java.time.LocalDate.now().minusDays(1).toString();
        mockMvc.perform(post("/api/v1/equipamentos/" + EQUIP_ID + "/agendamentos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"PREVENTIVA\",\"dataPrevista\":\"" + ontem + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void inicioComDataAberturaFuturaRetorna400() throws Exception {
        String amanha = java.time.LocalDate.now().plusDays(1).toString();
        mockMvc.perform(post("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/inicio")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dataAbertura\":\"" + amanha + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reagendamentoValidoRetorna200() throws Exception {
        ManutencaoEquipamentoResponseDTO resposta = new ManutencaoEquipamentoResponseDTO();
        resposta.setId(MANUT_ID);
        resposta.setStatus(StatusManutencao.AGENDADA);
        when(manutencaoService.reagendar(eq(MANUT_ID), any())).thenReturn(resposta);
        String futura = java.time.LocalDate.now().plusDays(10).toString();

        mockMvc.perform(post("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/reagendamento")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dataPrevista\":\"" + futura + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGENDADA"));
    }

    @Test
    void agendamentoValidoRetorna201() throws Exception {
        ManutencaoEquipamentoResponseDTO resposta = new ManutencaoEquipamentoResponseDTO();
        resposta.setId(MANUT_ID);
        when(manutencaoService.agendar(eq(EQUIP_ID), any())).thenReturn(resposta);
        String futura = java.time.LocalDate.now().plusDays(10).toString();

        mockMvc.perform(post("/api/v1/equipamentos/" + EQUIP_ID + "/agendamentos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"PREVENTIVA\",\"dataPrevista\":\"" + futura + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void getPainelRetorna200ComAtrasadasEProximas() throws Exception {
        when(painelService.montar(null)).thenReturn(new PainelManutencoesResponseDTO(List.of(), List.of()));

        mockMvc.perform(get("/api/v1/manutencoes-equipamento/painel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atrasadas").isArray())
                .andExpect(jsonPath("$.proximas").isArray());
    }
}
