package com.sgl.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sgl.dto.response.ArquivoRelatorioDTO;
import com.sgl.dto.response.RelatorioEquipamentosResponseDTO;
import com.sgl.dto.response.RelatorioManutencoesResponseDTO;
import com.sgl.model.enums.AgrupamentoRelatorioManutencao;
import com.sgl.model.enums.FormatoExportacaoRelatorio;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.service.RelatorioEquipamentosExportacaoService;
import com.sgl.service.RelatorioEquipamentosService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Relatórios do módulo de equipamentos: prévia em JSON e exportação (PDF/XLSX) com os mesmos filtros.
 * Quem pode gerar e o escopo (unidade inteira ou um laboratório) são decididos no serviço.
 */
@RestController
@RequestMapping("/api/v1/relatorios")
@RequiredArgsConstructor
@Tag(name = "Relatórios", description = "Consultas consolidadas para operação, gestão e fiscalização.")
public class RelatorioEquipamentosController {

    private final RelatorioEquipamentosService relatorioService;
    private final RelatorioEquipamentosExportacaoService exportacaoService;

    @Operation(summary = "Relatório de equipamentos", description = "Equipamentos por laboratório, com última e próxima manutenção. Sem laboratório: unidade inteira (só gestão).")
    @GetMapping("/equipamentos")
    public ResponseEntity<RelatorioEquipamentosResponseDTO> equipamentos(
            @RequestParam(required = false) UUID laboratorioId,
            @RequestParam(required = false) SituacaoEquipamento situacao) {
        return ResponseEntity.ok(relatorioService.gerarEquipamentos(laboratorioId, situacao));
    }

    @Operation(summary = "Exportar relatório de equipamentos", description = "Mesmos filtros da prévia; formato PDF ou XLSX.")
    @GetMapping("/equipamentos/exportar")
    public ResponseEntity<byte[]> exportarEquipamentos(
            @RequestParam FormatoExportacaoRelatorio formato,
            @RequestParam(required = false) UUID laboratorioId,
            @RequestParam(required = false) SituacaoEquipamento situacao) {
        return arquivo(exportacaoService.exportarEquipamentos(relatorioService.gerarEquipamentos(laboratorioId, situacao), formato));
    }

    @Operation(summary = "Relatório de manutenções", description = "Manutenções no período, agrupadas por equipamento ou laboratório, com totais por grupo. Datas no formato yyyy-MM-dd.")
    @GetMapping("/manutencoes-equipamento")
    public ResponseEntity<RelatorioManutencoesResponseDTO> manutencoes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) UUID laboratorioId,
            @RequestParam(required = false) UUID equipamentoId,
            @RequestParam(required = false) TipoManutencao tipo,
            @RequestParam(required = false) StatusManutencao status,
            @RequestParam(required = false) SituacaoPrazo situacaoPrazo,
            @RequestParam(required = false) AgrupamentoRelatorioManutencao agrupamento) {
        return ResponseEntity.ok(relatorioService.gerarManutencoes(inicio, fim, laboratorioId, equipamentoId,
                tipo, status, situacaoPrazo, agrupamento));
    }

    @Operation(summary = "Exportar relatório de manutenções", description = "Mesmos filtros da prévia; formato PDF ou XLSX.")
    @GetMapping("/manutencoes-equipamento/exportar")
    public ResponseEntity<byte[]> exportarManutencoes(
            @RequestParam FormatoExportacaoRelatorio formato,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) UUID laboratorioId,
            @RequestParam(required = false) UUID equipamentoId,
            @RequestParam(required = false) TipoManutencao tipo,
            @RequestParam(required = false) StatusManutencao status,
            @RequestParam(required = false) SituacaoPrazo situacaoPrazo,
            @RequestParam(required = false) AgrupamentoRelatorioManutencao agrupamento) {
        RelatorioManutencoesResponseDTO relatorio = relatorioService.gerarManutencoes(inicio, fim, laboratorioId,
                equipamentoId, tipo, status, situacaoPrazo, agrupamento);
        return arquivo(exportacaoService.exportarManutencoes(relatorio, formato));
    }

    /** Resposta de download: nome do arquivo em UTF-8, tipo e tamanho corretos. */
    private static ResponseEntity<byte[]> arquivo(ArquivoRelatorioDTO arquivo) {
        String disposition = ContentDisposition.attachment()
                .filename(arquivo.nomeArquivo(), StandardCharsets.UTF_8)
                .build()
                .toString();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(arquivo.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .contentLength(arquivo.conteudo().length)
                .body(arquivo.conteudo());
    }
}
