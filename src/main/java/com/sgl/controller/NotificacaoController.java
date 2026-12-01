package com.sgl.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sgl.dto.response.NotificacaoResponseDTO;
import com.sgl.exception.ApiError;
import com.sgl.service.NotificacaoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Notificações", description = "Notificações do próprio usuário (sino); não dependem da Unidade em operação.")
@RestController
@RequestMapping("/api/v1/notificacoes")
@RequiredArgsConstructor
public class NotificacaoController {

    private final NotificacaoService service;

    @Operation(summary = "Listar notificações do usuário", description = "Da mais recente para a mais antiga; size padrão 20, máximo 100.")
    @ApiResponse(responseCode = "200", description = "Notificações listadas", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<List<NotificacaoResponseDTO>> listar(
            @RequestParam(defaultValue = "false") boolean somenteNaoLidas,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(service.listar(somenteNaoLidas, page, size));
    }

    @Operation(summary = "Contar notificações não lidas")
    @GetMapping("/contagem")
    public ResponseEntity<Map<String, Long>> contagem() {
        return ResponseEntity.ok(Map.of("naoLidas", service.contarNaoLidas()));
    }

    @Operation(summary = "Marcar uma notificação como lida")
    @ApiResponses({@ApiResponse(responseCode = "204", description = "Marcada como lida"), @ApiResponse(responseCode = "404", description = "Notificação não encontrada", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/{id}/leitura")
    public ResponseEntity<Void> marcarComoLida(@PathVariable UUID id) {
        service.marcarComoLida(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Marcar todas as notificações como lidas")
    @PostMapping("/leitura")
    public ResponseEntity<Map<String, Integer>> marcarTodasComoLidas() {
        return ResponseEntity.ok(Map.of("marcadas", service.marcarTodasComoLidas()));
    }
}
