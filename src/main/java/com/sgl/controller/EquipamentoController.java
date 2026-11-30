package com.sgl.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sgl.dto.request.BaixaEquipamentoRequestDTO;
import com.sgl.dto.request.EquipamentoRequestDTO;
import com.sgl.dto.response.EquipamentoResponseDTO;
import com.sgl.exception.ApiError;
import com.sgl.service.EquipamentoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Equipamentos", description = "Cadastro, edição, baixa e exclusão de equipamentos dos laboratórios.")
@RestController
@RequestMapping("/api/v1/equipamentos")
@RequiredArgsConstructor
public class EquipamentoController {

    private final EquipamentoService equipamentoService;

    @Operation(summary = "Listar equipamentos do laboratório", description = "Lista, em ordem alfabética, os equipamentos de um laboratório da unidade em operação.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Equipamentos listados", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Unidade não informada", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @GetMapping
    public ResponseEntity<List<EquipamentoResponseDTO>> listar(@RequestParam UUID laboratorioId) {
        return ResponseEntity.ok(equipamentoService.listarPorLaboratorio(laboratorioId));
    }

    @Operation(summary = "Buscar equipamento por ID", description = "Retorna um equipamento pelo UUID público.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Equipamento encontrado", useReturnTypeSchema = true), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @GetMapping("/{id}")
    public ResponseEntity<EquipamentoResponseDTO> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(equipamentoService.buscarPorId(id));
    }

    @Operation(summary = "Cadastrar equipamento", description = "Cadastra um equipamento em um laboratório ativo. Exige ser gestão ou responsável pelo laboratório.")
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Equipamento criado", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou regra de negócio violada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Laboratório não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping
    public ResponseEntity<EquipamentoResponseDTO> criar(@Valid @RequestBody EquipamentoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(equipamentoService.criar(dto));
    }

    @Operation(summary = "Atualizar equipamento", description = "Edita os dados do equipamento. Não permite trocar de laboratório nem editar equipamento inativo.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Equipamento atualizado", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou regra de negócio violada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PutMapping("/{id}")
    public ResponseEntity<EquipamentoResponseDTO> atualizar(@PathVariable UUID id, @Valid @RequestBody EquipamentoRequestDTO dto) {
        return ResponseEntity.ok(equipamentoService.atualizar(id, dto));
    }

    @Operation(summary = "Dar baixa no equipamento", description = "Marca o equipamento como inativo, com data e motivo. Falha se houver manutenção aberta.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Baixa registrada", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou regra de negócio violada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/{id}/baixa")
    public ResponseEntity<EquipamentoResponseDTO> baixar(@PathVariable UUID id, @Valid @RequestBody BaixaEquipamentoRequestDTO dto) {
        return ResponseEntity.ok(equipamentoService.baixar(id, dto));
    }

    @Operation(summary = "Excluir equipamento", description = "Exclui o equipamento, desde que não tenha manutenções registradas.")
    @ApiResponses({@ApiResponse(responseCode = "204", description = "Equipamento excluído"), @ApiResponse(responseCode = "400", description = "Equipamento com manutenções registradas", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable UUID id) {
        equipamentoService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
