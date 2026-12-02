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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sgl.dto.request.AgendamentoManutencaoRequestDTO;
import com.sgl.dto.request.CancelamentoManutencaoRequestDTO;
import com.sgl.dto.request.ConclusaoManutencaoRequestDTO;
import com.sgl.dto.request.InicioManutencaoRequestDTO;
import com.sgl.dto.request.ManutencaoEquipamentoRequestDTO;
import com.sgl.dto.request.ReagendamentoManutencaoRequestDTO;
import com.sgl.dto.response.ManutencaoEquipamentoResponseDTO;
import com.sgl.dto.response.PainelManutencoesResponseDTO;
import com.sgl.exception.ApiError;
import com.sgl.service.ManutencaoEquipamentoService;
import com.sgl.service.PainelManutencaoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Manutenções de equipamentos", description = "Registro, edição, conclusão e cancelamento de manutenções; a situação do equipamento é automática.")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ManutencaoEquipamentoController {

    private final ManutencaoEquipamentoService manutencaoService;
    private final PainelManutencaoService painelService;

    @Operation(summary = "Listar manutenções do equipamento", description = "Histórico do equipamento, da mais recente para a mais antiga.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Manutenções listadas", useReturnTypeSchema = true), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @GetMapping("/equipamentos/{equipamentoId}/manutencoes")
    public ResponseEntity<List<ManutencaoEquipamentoResponseDTO>> listar(@PathVariable UUID equipamentoId) {
        return ResponseEntity.ok(manutencaoService.listarPorEquipamento(equipamentoId));
    }

    @Operation(summary = "Registrar manutenção", description = "Abre uma manutenção (ou registra uma já concluída, se vier dataConclusao). Recalcula a situação do equipamento.")
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Manutenção registrada", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou regra de negócio violada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/equipamentos/{equipamentoId}/manutencoes")
    public ResponseEntity<ManutencaoEquipamentoResponseDTO> registrar(@PathVariable UUID equipamentoId, @Valid @RequestBody ManutencaoEquipamentoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(manutencaoService.registrar(equipamentoId, dto));
    }

    @Operation(summary = "Atualizar manutenção", description = "Edita os dados de uma manutenção que não esteja cancelada.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Manutenção atualizada", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou regra de negócio violada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Manutenção não encontrada", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PutMapping("/manutencoes-equipamento/{id}")
    public ResponseEntity<ManutencaoEquipamentoResponseDTO> atualizar(@PathVariable UUID id, @Valid @RequestBody ManutencaoEquipamentoRequestDTO dto) {
        return ResponseEntity.ok(manutencaoService.atualizar(id, dto));
    }

    @Operation(summary = "Concluir manutenção", description = "Conclui uma manutenção aberta ou agendada; o equipamento volta a EM_USO se não restar outra aberta que o deixe parado.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Manutenção concluída", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou manutenção não está aberta nem agendada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Manutenção não encontrada", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/manutencoes-equipamento/{id}/conclusao")
    public ResponseEntity<ManutencaoEquipamentoResponseDTO> concluir(@PathVariable UUID id, @Valid @RequestBody ConclusaoManutencaoRequestDTO dto) {
        return ResponseEntity.ok(manutencaoService.concluir(id, dto));
    }

    @Operation(summary = "Cancelar manutenção", description = "Cancela uma manutenção aberta ou agendada, com motivo; se for de plano ativo, gera a próxima.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Manutenção cancelada", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou manutenção não está aberta nem agendada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Manutenção não encontrada", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/manutencoes-equipamento/{id}/cancelamento")
    public ResponseEntity<ManutencaoEquipamentoResponseDTO> cancelar(@PathVariable UUID id, @Valid @RequestBody CancelamentoManutencaoRequestDTO dto) {
        return ResponseEntity.ok(manutencaoService.cancelar(id, dto));
    }

    @Operation(summary = "Agendar manutenção", description = "Cria uma manutenção AGENDADA avulsa (sem plano) com a data prevista.")
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Manutenção agendada", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou equipamento baixado", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Equipamento não encontrado", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/equipamentos/{equipamentoId}/agendamentos")
    public ResponseEntity<ManutencaoEquipamentoResponseDTO> agendar(@PathVariable UUID equipamentoId, @Valid @RequestBody AgendamentoManutencaoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(manutencaoService.agendar(equipamentoId, dto));
    }

    @Operation(summary = "Iniciar manutenção agendada", description = "Passa a manutenção de AGENDADA para ABERTA e recalcula a situação do equipamento.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Manutenção iniciada", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou manutenção não está agendada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Manutenção não encontrada", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/manutencoes-equipamento/{id}/inicio")
    public ResponseEntity<ManutencaoEquipamentoResponseDTO> iniciar(@PathVariable UUID id, @Valid @RequestBody InicioManutencaoRequestDTO dto) {
        return ResponseEntity.ok(manutencaoService.iniciar(id, dto));
    }

    @Operation(summary = "Reagendar manutenção", description = "Muda a data prevista de uma manutenção agendada.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Manutenção reagendada", useReturnTypeSchema = true), @ApiResponse(responseCode = "400", description = "Dados inválidos ou manutenção não está agendada", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "403", description = "Sem permissão no laboratório", content = @Content(schema = @Schema(implementation = ApiError.class))), @ApiResponse(responseCode = "404", description = "Manutenção não encontrada", content = @Content(schema = @Schema(implementation = ApiError.class)))})
    @PostMapping("/manutencoes-equipamento/{id}/reagendamento")
    public ResponseEntity<ManutencaoEquipamentoResponseDTO> reagendar(@PathVariable UUID id, @Valid @RequestBody ReagendamentoManutencaoRequestDTO dto) {
        return ResponseEntity.ok(manutencaoService.reagendar(id, dto));
    }

    @Operation(summary = "Painel de manutenções", description = "Manutenções atrasadas e próximas do vencimento, no escopo do usuário (gestão: unidade inteira; responsável: seus laboratórios).")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Painel montado", useReturnTypeSchema = true)})
    @GetMapping("/manutencoes-equipamento/painel")
    public ResponseEntity<PainelManutencoesResponseDTO> painel(@RequestParam(required = false) UUID laboratorioId) {
        return ResponseEntity.ok(painelService.montar(laboratorioId));
    }
}
