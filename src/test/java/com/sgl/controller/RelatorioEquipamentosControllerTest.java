package com.sgl.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.hamcrest.Matchers;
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
import com.sgl.dto.response.ArquivoRelatorioDTO;
import com.sgl.dto.response.RelatorioEquipamentosResponseDTO;
import com.sgl.model.enums.FormatoExportacaoRelatorio;
import com.sgl.service.RelatorioEquipamentosExportacaoService;
import com.sgl.service.RelatorioEquipamentosService;

/**
 * Fatia web de {@link RelatorioEquipamentosController}: rotas, parâmetros e cabeçalhos do arquivo.
 * Regras e conteúdo são testados nos serviços.
 */
@WebMvcTest(RelatorioEquipamentosController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class RelatorioEquipamentosControllerTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }

    private static final UUID LAB_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private RelatorioEquipamentosService relatorioService;
    @MockitoBean
    private RelatorioEquipamentosExportacaoService exportacaoService;

    @Test
    void previaDeEquipamentosRetorna200() throws Exception {
        when(relatorioService.gerarEquipamentos(LAB_ID, null)).thenReturn(new RelatorioEquipamentosResponseDTO(
                LocalDateTime.of(2026, 12, 2, 9, 0), "Lab Química", null, 0, Map.of(), List.of()));

        mockMvc.perform(get("/api/v1/relatorios/equipamentos").param("laboratorioId", LAB_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.laboratorioNome").value("Lab Química"));
    }

    @Test
    void exportarManutencoesEmXlsxDevolveAnexoComNomeEContentType() throws Exception {
        when(exportacaoService.exportarManutencoes(any(), eq(FormatoExportacaoRelatorio.XLSX))).thenReturn(
                new ArquivoRelatorioDTO(new byte[] {1, 2, 3}, "manutencoes-equipamento-20261202-090000.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

        mockMvc.perform(get("/api/v1/relatorios/manutencoes-equipamento/exportar")
                        .param("formato", "XLSX").param("laboratorioId", LAB_ID.toString())
                        .param("inicio", "2026-11-01").param("fim", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        Matchers.allOf(Matchers.containsString("manutencoes-equipamento-"), Matchers.containsString(".xlsx"))))
                .andExpect(header().string("Content-Type",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    @Test
    void datasInvalidasRetornam400() throws Exception {
        mockMvc.perform(get("/api/v1/relatorios/manutencoes-equipamento").param("inicio", "02/12/2026"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void periodoEhRepassadoComoData() throws Exception {
        mockMvc.perform(get("/api/v1/relatorios/manutencoes-equipamento")
                        .param("inicio", "2026-11-01").param("fim", "2026-11-30").param("laboratorioId", LAB_ID.toString()))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(relatorioService).gerarManutencoes(LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30), LAB_ID, null, null, null, null, null);
    }
}
