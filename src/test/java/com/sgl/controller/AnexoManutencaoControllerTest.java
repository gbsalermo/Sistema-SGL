package com.sgl.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sgl.config.SecurityConfig;
import com.sgl.dto.response.AnexoManutencaoResponseDTO;
import com.sgl.service.AnexoManutencaoService;
import com.sgl.service.anexos.AnexoDownload;

/** Fatia web de {@link AnexoManutencaoController}: multipart, download e limite de tamanho. */
@WebMvcTest(AnexoManutencaoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class AnexoManutencaoControllerTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }

    private static final UUID MANUT_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID ANEXO_ID = UUID.fromString("00000000-0000-0000-0000-000000000006");

    @Autowired private MockMvc mockMvc;
    @MockitoBean private AnexoManutencaoService anexoService;

    @Test
    void uploadMultipartRetorna201() throws Exception {
        when(anexoService.enviar(eq(MANUT_ID), any())).thenReturn(new AnexoManutencaoResponseDTO(
                ANEXO_ID, "laudo.pdf", "application/pdf", 14, "Juliana", LocalDateTime.of(2026, 12, 2, 10, 0)));

        mockMvc.perform(multipart("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/anexos")
                        .file(new MockMultipartFile("arquivo", "laudo.pdf", "application/pdf", "%PDF-1.7".getBytes())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ANEXO_ID.toString()));
    }

    @Test
    void downloadUsaNomeOriginalEmUtf8() throws Exception {
        byte[] pdf = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        when(anexoService.baixar(ANEXO_ID)).thenReturn(
                new AnexoDownload(new ByteArrayResource(pdf), "laudo técnico.pdf", "application/pdf", pdf.length));

        mockMvc.perform(get("/api/v1/anexos-manutencao/" + ANEXO_ID + "/conteudo"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        Matchers.containsString("filename*=UTF-8''laudo%20t%C3%A9cnico.pdf")));
    }

    @Test
    void arquivoAcimaDoLimiteRetorna400ComMensagem() throws Exception {
        when(anexoService.enviar(eq(MANUT_ID), any())).thenThrow(new MaxUploadSizeExceededException(10L * 1024 * 1024));

        mockMvc.perform(multipart("/api/v1/manutencoes-equipamento/" + MANUT_ID + "/anexos")
                        .file(new MockMultipartFile("arquivo", "grande.pdf", "application/pdf", "%PDF".getBytes())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O arquivo passa de 10 MB."));
    }
}
