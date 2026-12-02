package com.sgl.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sgl.dto.request.ReservaRequestDTO;
import com.sgl.dto.response.AgendaEquipamentoDTO;
import com.sgl.dto.response.EquipamentoReservavelDTO;
import com.sgl.dto.response.ReservaResponseDTO;
import com.sgl.service.reservas.ReservaEquipamentoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Reserva de equipamentos: aberta a qualquer usuário ativo da unidade (regras no serviço). */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Reservas", description = "Reserva de equipamentos em blocos de 30 minutos.")
public class ReservaEquipamentoController {

    private final ReservaEquipamentoService reservaService;

    @Operation(summary = "Equipamentos reserváveis", description = "Da unidade inteira ou de um laboratório.")
    @GetMapping("/reservas/equipamentos")
    public ResponseEntity<List<EquipamentoReservavelDTO>> reservaveis(@RequestParam(required = false) UUID laboratorioId) {
        return ResponseEntity.ok(reservaService.listarReservaveis(laboratorioId));
    }

    @Operation(summary = "Agenda do equipamento", description = "Reservas, bloqueios e avisos de manutenção no período (até 31 dias; datas yyyy-MM-dd).")
    @GetMapping("/equipamentos/{id}/agenda")
    public ResponseEntity<AgendaEquipamentoDTO> agenda(@PathVariable UUID id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return ResponseEntity.ok(reservaService.agenda(id, de, ate));
    }

    @Operation(summary = "Reservar", description = "Horários locais de São Paulo, em blocos de 30 min do mesmo dia; 409 se o horário já foi ocupado.")
    @PostMapping("/equipamentos/{id}/reservas")
    public ResponseEntity<ReservaResponseDTO> reservar(@PathVariable UUID id, @Valid @RequestBody ReservaRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reservaService.reservar(id, dto));
    }

    @Operation(summary = "Cancelar reserva", description = "Quem reservou, o responsável pelo laboratório ou a gestão; só antes do início.")
    @PostMapping("/reservas/{id}/cancelamento")
    public ResponseEntity<ReservaResponseDTO> cancelar(@PathVariable UUID id) {
        return ResponseEntity.ok(reservaService.cancelar(id));
    }

    @Operation(summary = "Minhas reservas", description = "Reservas ativas da pessoa que ainda não terminaram.")
    @GetMapping("/reservas/minhas")
    public ResponseEntity<List<ReservaResponseDTO>> minhas() {
        return ResponseEntity.ok(reservaService.minhas());
    }
}
