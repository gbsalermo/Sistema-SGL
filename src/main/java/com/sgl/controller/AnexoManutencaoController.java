package com.sgl.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.sgl.dto.response.AnexoManutencaoResponseDTO;
import com.sgl.service.AnexoManutencaoService;
import com.sgl.service.anexos.AnexoDownload;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Anexos das manutenções: enviar (multipart, campo "arquivo"), listar, baixar e remover. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Equipamentos", description = "Equipamentos dos laboratórios e suas manutenções.")
public class AnexoManutencaoController {

    private final AnexoManutencaoService anexoService;

    @Operation(summary = "Listar anexos da manutenção")
    @GetMapping("/manutencoes-equipamento/{id}/anexos")
    public ResponseEntity<List<AnexoManutencaoResponseDTO>> listar(@PathVariable UUID id) {
        return ResponseEntity.ok(anexoService.listar(id));
    }

    @Operation(summary = "Enviar anexo", description = "PDF, JPG ou PNG, até 10 MB; no máximo 20 por manutenção.")
    @PostMapping(value = "/manutencoes-equipamento/{id}/anexos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AnexoManutencaoResponseDTO> enviar(@PathVariable UUID id,
            @RequestParam("arquivo") MultipartFile arquivo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(anexoService.enviar(id, arquivo));
    }

    @Operation(summary = "Baixar anexo")
    @GetMapping("/anexos-manutencao/{id}/conteudo")
    public ResponseEntity<Resource> baixar(@PathVariable UUID id) {
        AnexoDownload anexo = anexoService.baixar(id);
        // filename*=UTF-8'' preserva acentos e espaços do nome original com segurança.
        String disposition = ContentDisposition.attachment()
                .filename(anexo.nomeOriginal(), StandardCharsets.UTF_8)
                .build()
                .toString();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(anexo.contentType()))
                .contentLength(anexo.tamanhoBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .body(anexo.conteudo());
    }

    @Operation(summary = "Remover anexo")
    @DeleteMapping("/anexos-manutencao/{id}")
    public ResponseEntity<Void> remover(@PathVariable UUID id) {
        anexoService.remover(id);
        return ResponseEntity.noContent().build();
    }
}
