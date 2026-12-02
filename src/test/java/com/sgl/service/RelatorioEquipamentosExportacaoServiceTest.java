package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import com.sgl.dto.response.ArquivoRelatorioDTO;
import com.sgl.dto.response.GrupoRelatorioManutencaoDTO;
import com.sgl.dto.response.ItemRelatorioEquipamentoDTO;
import com.sgl.dto.response.ItemRelatorioManutencaoDTO;
import com.sgl.dto.response.RelatorioEquipamentosResponseDTO;
import com.sgl.dto.response.RelatorioManutencoesResponseDTO;
import com.sgl.model.enums.AgrupamentoRelatorioManutencao;
import com.sgl.model.enums.FormatoExportacaoRelatorio;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;

/**
 * Testes de {@link RelatorioEquipamentosExportacaoService}: os arquivos são válidos (PDF começa com
 * "%PDF"; XLSX abre no POI), têm as abas e linhas certas e tratam vazio e valores nulos.
 */
class RelatorioEquipamentosExportacaoServiceTest {

    private final RelatorioEquipamentosExportacaoService service = new RelatorioEquipamentosExportacaoService();
    private static final LocalDateTime GERADO = LocalDateTime.of(2026, 12, 2, 9, 0);

    private static Map<SituacaoEquipamento, Long> contagem(long emUso) {
        Map<SituacaoEquipamento, Long> m = new EnumMap<>(SituacaoEquipamento.class);
        m.put(SituacaoEquipamento.EM_USO, emUso);
        m.put(SituacaoEquipamento.EM_MANUTENCAO, 0L);
        m.put(SituacaoEquipamento.INATIVO, 0L);
        return m;
    }

    private static Map<TipoManutencao, Long> porTipo(long corretivas) {
        Map<TipoManutencao, Long> m = new EnumMap<>(TipoManutencao.class);
        for (TipoManutencao t : TipoManutencao.values()) m.put(t, 0L);
        m.put(TipoManutencao.CORRETIVA, corretivas);
        return m;
    }

    private static RelatorioEquipamentosResponseDTO equipamentos(List<ItemRelatorioEquipamentoDTO> itens) {
        return new RelatorioEquipamentosResponseDTO(GERADO, "Lab Química", null, itens.size(), contagem(itens.size()), itens);
    }

    /** Uma corretiva sem custo e sem preventiva/calibração: percentual nulo. */
    private static RelatorioManutencoesResponseDTO manutencoes(boolean vazio) {
        ItemRelatorioManutencaoDTO item = new ItemRelatorioManutencaoDTO(UUID.randomUUID(), "Balança", "Lab Química",
                TipoManutencao.CORRETIVA, StatusManutencao.CONCLUIDA, null, LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 4), true, 3, null, null, null, null, null, null);
        List<ItemRelatorioManutencaoDTO> itens = vazio ? List.of() : List.of(item);
        GrupoRelatorioManutencaoDTO grupo = new GrupoRelatorioManutencaoDTO(UUID.randomUUID(), "Balança", itens.size(),
                porTipo(itens.size()), BigDecimal.ZERO, vazio ? 0 : 3, null, itens);
        GrupoRelatorioManutencaoDTO total = new GrupoRelatorioManutencaoDTO(null, "Total", itens.size(),
                porTipo(itens.size()), BigDecimal.ZERO, vazio ? 0 : 3, null, List.of());
        return new RelatorioManutencoesResponseDTO(GERADO, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                "Lab Química", null, null, null, null, AgrupamentoRelatorioManutencao.EQUIPAMENTO, total,
                vazio ? List.of() : List.of(grupo));
    }

    private static XSSFWorkbook abrir(ArquivoRelatorioDTO arquivo) throws Exception {
        return new XSSFWorkbook(new ByteArrayInputStream(arquivo.conteudo()));
    }

    /** Procura o texto em qualquer célula da aba (o layout exato das linhas pode mudar). */
    private static boolean contem(Sheet aba, String texto) {
        for (Row row : aba) {
            for (Cell cell : row) {
                if (cell.toString().equals(texto)) return true;
            }
        }
        return false;
    }

    @Test
    void pdfDeEquipamentosComecaComAssinaturaPdf() {
        ItemRelatorioEquipamentoDTO item = new ItemRelatorioEquipamentoDTO(UUID.randomUUID(), "Balança", "Shimadzu",
                null, (short) 2018, null, "ENT-1", "Lab Química", SituacaoEquipamento.EM_USO, null,
                LocalDate.of(2026, 12, 10), SituacaoPrazo.PROXIMA);

        ArquivoRelatorioDTO arquivo = service.exportarEquipamentos(equipamentos(List.of(item)), FormatoExportacaoRelatorio.PDF);

        assertEquals("%PDF", new String(arquivo.conteudo(), 0, 4, StandardCharsets.US_ASCII));
        assertEquals("application/pdf", arquivo.contentType());
        assertTrue(arquivo.nomeArquivo().matches("equipamentos-\\d{8}-\\d{6}\\.pdf"), arquivo.nomeArquivo());
    }

    @Test
    void xlsxDeManutencoesTemAbasManutencoesEResumo() throws Exception {
        ArquivoRelatorioDTO arquivo = service.exportarManutencoes(manutencoes(false), FormatoExportacaoRelatorio.XLSX);

        try (XSSFWorkbook wb = abrir(arquivo)) {
            assertEquals("Manutenções", wb.getSheetName(0));
            assertEquals("Resumo por grupo", wb.getSheetName(1));
            assertTrue(contem(wb.getSheetAt(0), "Grupo"));
            assertTrue(contem(wb.getSheetAt(1), "Total"));
        }
        assertTrue(arquivo.nomeArquivo().matches("manutencoes-equipamento-\\d{8}-\\d{6}\\.xlsx"), arquivo.nomeArquivo());
    }

    @Test
    void relatorioVazioGeraArquivosValidos() throws Exception {
        ArquivoRelatorioDTO pdf = service.exportarManutencoes(manutencoes(true), FormatoExportacaoRelatorio.PDF);
        assertEquals("%PDF", new String(pdf.conteudo(), 0, 4, StandardCharsets.US_ASCII));

        try (XSSFWorkbook wb = abrir(service.exportarEquipamentos(equipamentos(List.of()), FormatoExportacaoRelatorio.XLSX))) {
            assertTrue(contem(wb.getSheetAt(0), "Nenhum registro encontrado."));
        }
    }

    @Test
    void percentualNuloApareceComoTraco() throws Exception {
        try (XSSFWorkbook wb = abrir(service.exportarManutencoes(manutencoes(false), FormatoExportacaoRelatorio.XLSX))) {
            Sheet resumo = wb.getSheetAt(1);
            int colunaNoPrazo = -1;
            Row cabecalho = null;
            for (Row row : resumo) {
                for (Cell cell : row) {
                    if (cell.toString().equals("No prazo (%)")) {
                        colunaNoPrazo = cell.getColumnIndex();
                        cabecalho = row;
                    }
                }
            }
            assertTrue(colunaNoPrazo >= 0, "coluna 'No prazo (%)' não encontrada");
            Row primeiroGrupo = resumo.getRow(cabecalho.getRowNum() + 1);
            assertEquals("—", primeiroGrupo.getCell(colunaNoPrazo).toString());
        }
    }

    // Revisão final (M2): a aba de resumo também mostra os filtros, e o autofiltro não inclui a
    // linha Total (senão, ao ordenar por custo, o Total iria parar no meio da tabela).
    @Test
    void resumoTemFiltrosNoTopoEAutofiltroSemALinhaTotal() throws Exception {
        try (XSSFWorkbook wb = abrir(service.exportarManutencoes(manutencoes(false), FormatoExportacaoRelatorio.XLSX))) {
            Sheet resumo = wb.getSheetAt(1);
            boolean temPeriodo = false;
            int linhaTotal = -1;
            for (Row row : resumo) {
                String primeira = row.getCell(0) == null ? "" : row.getCell(0).toString();
                if (primeira.startsWith("Período: 01/11/2026 a 30/11/2026")) temPeriodo = true;
                if (primeira.equals("Total")) linhaTotal = row.getRowNum();
            }
            assertTrue(temPeriodo, "filtros ausentes na aba de resumo");
            String ref = ((org.apache.poi.xssf.usermodel.XSSFSheet) resumo).getCTWorksheet().getAutoFilter().getRef();
            int ultimaDoFiltro = Integer.parseInt(ref.replaceAll("^.*:[A-Z]+", ""));
            assertTrue(ultimaDoFiltro - 1 < linhaTotal, "autofiltro inclui a linha Total: " + ref);
        }
    }
}
