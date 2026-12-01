package com.sgl.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sgl.security.CurrentUser;
import com.sgl.security.PapelPolicy;
import com.sgl.service.alertas.AlertaManutencaoRotina;
import com.sgl.service.alertas.ResultadoRotinaAlertas;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Alertas de manutenção (admin)", description = "Disparo manual da rotina diária; apenas Administrador geral.")
@RestController
@RequestMapping("/api/v1/admin/alertas-manutencao")
@RequiredArgsConstructor
public class AlertaManutencaoAdminController {

    private final AlertaManutencaoRotina rotina;

    @Operation(summary = "Executar a rotina de alertas agora",
            description = "Idempotente no dia: marcos já registrados não são reenviados.")
    @ApiResponse(responseCode = "200", description = "Rotina executada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Apenas o Administrador geral")
    @PostMapping("/execucao")
    public ResponseEntity<ResultadoRotinaAlertas> executar() {
        // ApiSecurityConfig already restricts /api/v1/admin/** to the Administrador geral; this check is a second layer.
        if (!PapelPolicy.isAdministradorGeral(CurrentUser.get().papeis())) {
            throw new AccessDeniedException("Apenas o Administrador geral pode executar a rotina de alertas.");
        }
        return ResponseEntity.ok(rotina.executar());
    }
}
