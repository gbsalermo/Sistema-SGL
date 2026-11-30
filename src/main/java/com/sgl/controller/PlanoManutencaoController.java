package com.sgl.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sgl.dto.request.PlanoManutencaoRequestDTO;
import com.sgl.dto.request.ReativacaoPlanoRequestDTO;
import com.sgl.dto.response.PlanoManutencaoResponseDTO;
import com.sgl.exception.ApiError;
import com.sgl.service.PlanoManutencaoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Planos de manutenção", description = "Planos de manutenção periódica de equipamentos: cadastro, edição, suspensão e reativação.")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PlanoManutencaoController {

    private final PlanoManutencaoService planoService;

    @Operation(summary = "Listar planos do equipamento")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Planos listados", useReturnTypeSchema = true), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @GetMapping("/equipamentos/{equipamentoId}/planos-manutencao")
    public ResponseEntity<List<PlanoManutencaoResponseDTO>> listar(@PathVariable UUID equipamentoId) {
        return ResponseEntity.ok(planoService.listar(equipamentoId));
    }

    @Operation(summary = "Criar plano de manutenção", description = "Cria o plano e agenda a primeira manutenção na data informada.")
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Plano criado", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou regra de negócio violada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/equipamentos/{equipamentoId}/planos-manutencao")
    public ResponseEntity<PlanoManutencaoResponseDTO> criar(@PathVariable UUID equipamentoId, @Valid @RequestBody PlanoManutencaoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(planoService.criar(equipamentoId, dto));
    }

    @Operation(summary = "Atualizar plano", description = "Muda periodicidade, antecedência e descrição; não muda o tipo nem move a manutenção agendada.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Plano atualizado", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Plano não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PutMapping("/planos-manutencao/{id}")
    public ResponseEntity<PlanoManutencaoResponseDTO> atualizar(@PathVariable UUID id, @Valid @RequestBody PlanoManutencaoRequestDTO dto) {
        return ResponseEntity.ok(planoService.atualizar(id, dto));
    }

    @Operation(summary = "Suspender plano", description = "Desativa o plano e cancela a manutenção agendada.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Plano suspenso", useReturnTypeSchema = true), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Plano não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/planos-manutencao/{id}/desativacao")
    public ResponseEntity<PlanoManutencaoResponseDTO> desativar(@PathVariable UUID id) {
        return ResponseEntity.ok(planoService.desativar(id));
    }

    @Operation(summary = "Reativar plano", description = "Reativa o plano e agenda uma manutenção na data informada.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Plano reativado", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou plano já agendado", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Plano não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/planos-manutencao/{id}/reativacao")
    public ResponseEntity<PlanoManutencaoResponseDTO> reativar(@PathVariable UUID id, @Valid @RequestBody ReativacaoPlanoRequestDTO dto) {
        return ResponseEntity.ok(planoService.reativar(id, dto));
    }
}
