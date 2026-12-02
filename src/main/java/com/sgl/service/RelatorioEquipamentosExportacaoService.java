package com.sgl.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sgl.dto.response.ArquivoRelatorioDTO;
import com.sgl.dto.response.GrupoRelatorioManutencaoDTO;
import com.sgl.dto.response.ItemRelatorioEquipamentoDTO;
import com.sgl.dto.response.ItemRelatorioManutencaoDTO;
import com.sgl.dto.response.RelatorioEquipamentosResponseDTO;
import com.sgl.dto.response.RelatorioManutencoesResponseDTO;
import com.sgl.model.enums.AgrupamentoRelatorioManutencao;
import com.sgl.model.enums.ExecutorManutencao;
import com.sgl.model.enums.FormatoExportacaoRelatorio;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;

/**
 * Gera o PDF e o XLSX dos relatórios de equipamentos e de manutenções, a partir dos mesmos DTOs da
 * prévia (regra de {@code docs/EXPORTACAO_RELATORIOS.md}: prévia, PDF e XLSX = mesma consulta).
 *
 * <p>Segue o visual dos demais relatórios do SGL: A4 paisagem com logo, título, data de geração,
 * filtros e resumo; no XLSX, cabeçalho congelado, autofiltro e colunas ajustadas.
 */
@Service
public class RelatorioEquipamentosExportacaoService {

    private static final String MIME_PDF = "application/pdf";
    private static final String MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final DateTimeFormatter ARQUIVO_DATA = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final String TRACO = "—";
    private static final String VAZIO = "Nenhum registro encontrado.";
    private static final Color AZUL = new Color(13, 43, 94);

    private static final String[] COLUNAS_EQUIPAMENTOS = {"Nome", "Marca", "Modelo", "Ano", "Nº de série",
            "Patrimônio", "Laboratório", "Situação", "Última manutenção", "Próxima manutenção", "Prazo"};
    private static final String[] COLUNAS_RESUMO = {"Grupo", "Quantidade", "Preventivas", "Corretivas",
            "Calibrações", "Verificações", "Custo total (R$)", "Dias parado", "No prazo (%)"};

    // =====================================================================
    // Pontos de entrada
    // =====================================================================

    public ArquivoRelatorioDTO exportarEquipamentos(RelatorioEquipamentosResponseDTO r, FormatoExportacaoRelatorio formato) {
        String base = "equipamentos-" + r.geradoEm().format(ARQUIVO_DATA);
        return formato == FormatoExportacaoRelatorio.PDF
                ? new ArquivoRelatorioDTO(pdfEquipamentos(r), base + ".pdf", MIME_PDF)
                : new ArquivoRelatorioDTO(xlsxEquipamentos(r), base + ".xlsx", MIME_XLSX);
    }

    public ArquivoRelatorioDTO exportarManutencoes(RelatorioManutencoesResponseDTO r, FormatoExportacaoRelatorio formato) {
        String base = "manutencoes-equipamento-" + r.geradoEm().format(ARQUIVO_DATA);
        return formato == FormatoExportacaoRelatorio.PDF
                ? new ArquivoRelatorioDTO(pdfManutencoes(r), base + ".pdf", MIME_PDF)
                : new ArquivoRelatorioDTO(xlsxManutencoes(r), base + ".xlsx", MIME_XLSX);
    }

    // =====================================================================
    // Equipamentos
    // =====================================================================

    private byte[] pdfEquipamentos(RelatorioEquipamentosResponseDTO r) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = abrirPdf(out, "Equipamentos por Laboratório", r.geradoEm());
            doc.add(meta("Laboratório: " + laboratorio(r.laboratorioNome())
                    + "   |   Situação: " + (r.situacao() == null ? "Todas" : rotulo(r.situacao()))));
            doc.add(meta("Total: " + r.total() + "   |   " + resumoSituacoes(r.porSituacao())));
            doc.add(new Paragraph(" "));

            PdfPTable tabela = tabelaPdf(COLUNAS_EQUIPAMENTOS,
                    new float[]{2.2f, 1.3f, 1.3f, 0.6f, 1.2f, 1.1f, 1.8f, 1.1f, 1.1f, 1.1f, 0.9f});
            for (ItemRelatorioEquipamentoDTO i : r.itens()) {
                linhaPdf(tabela, i.nome(), texto(i.marca()), texto(i.modelo()), texto(i.anoFabricacao()),
                        texto(i.numeroSerie()), texto(i.patrimonio()), i.laboratorioNome(), rotulo(i.situacao()),
                        data(i.ultimaManutencao()), data(i.proximaDataPrevista()), rotulo(i.situacaoPrazo()));
            }
            adicionarOuVazio(doc, tabela, r.itens().isEmpty(), COLUNAS_EQUIPAMENTOS.length);
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível gerar o PDF de equipamentos.", e);
        }
    }

    private byte[] xlsxEquipamentos(RelatorioEquipamentosResponseDTO r) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Estilos estilos = new Estilos(wb);
            Sheet aba = wb.createSheet("Equipamentos");
            aba.setDisplayGridlines(false);
            titulo(aba, estilos, "SGL — Equipamentos por Laboratório", r.geradoEm(), COLUNAS_EQUIPAMENTOS.length);
            pares(aba.createRow(3), "Laboratório", laboratorio(r.laboratorioNome()),
                    "Situação", r.situacao() == null ? "Todas" : rotulo(r.situacao()));
            pares(aba.createRow(4), "Total", String.valueOf(r.total()), "Por situação", resumoSituacoes(r.porSituacao()));

            int cabecalho = 6;
            int linha = cabecalhoXlsx(aba, estilos, cabecalho, COLUNAS_EQUIPAMENTOS);
            for (ItemRelatorioEquipamentoDTO i : r.itens()) {
                Row row = aba.createRow(linha++);
                valores(row, i.nome(), texto(i.marca()), texto(i.modelo()), texto(i.anoFabricacao()),
                        texto(i.numeroSerie()), texto(i.patrimonio()), i.laboratorioNome(), rotulo(i.situacao()),
                        data(i.ultimaManutencao()), data(i.proximaDataPrevista()), rotulo(i.situacaoPrazo()));
            }
            if (r.itens().isEmpty()) {
                aba.createRow(linha++).createCell(0).setCellValue(VAZIO);
            }
            finalizarAba(aba, cabecalho, linha, COLUNAS_EQUIPAMENTOS.length);
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível gerar o XLSX de equipamentos.", e);
        }
    }

    // =====================================================================
    // Manutenções
    // =====================================================================

    /** Colunas das linhas de manutenção; a primeira é o "outro" eixo (não o do agrupamento). */
    private static String[] colunasManutencao(AgrupamentoRelatorioManutencao agrupamento) {
        String outro = agrupamento == AgrupamentoRelatorioManutencao.LABORATORIO ? "Equipamento" : "Laboratório";
        return new String[]{outro, "Tipo", "Status", "Prevista", "Abertura", "Conclusão", "Dias parado",
                "Custo (R$)", "Executor", "OS/NF", "Prazo"};
    }

    private static String outroEixo(AgrupamentoRelatorioManutencao agrupamento, ItemRelatorioManutencaoDTO i) {
        return agrupamento == AgrupamentoRelatorioManutencao.LABORATORIO ? i.equipamentoNome() : i.laboratorioNome();
    }

    private byte[] pdfManutencoes(RelatorioManutencoesResponseDTO r) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = abrirPdf(out, "Manutenções de Equipamentos", r.geradoEm());
            for (String filtro : filtros(r)) {
                doc.add(meta(filtro));
            }
            doc.add(meta("Resumo geral — " + resumoGrupo(r.total())));
            doc.add(new Paragraph(" "));

            String[] colunas = colunasManutencao(r.agrupamento());
            if (r.grupos().isEmpty()) {
                adicionarOuVazio(doc, tabelaPdf(colunas, null), true, colunas.length);
            }
            com.lowagie.text.Font subtitulo = new com.lowagie.text.Font(
                    com.lowagie.text.Font.HELVETICA, 11, com.lowagie.text.Font.BOLD, AZUL);
            for (GrupoRelatorioManutencaoDTO g : r.grupos()) {
                Paragraph nomeGrupo = new Paragraph(g.nome(), subtitulo);
                // Espaço entre o título do grupo e a tabela: sem ele as letras de baixo ficam cortadas.
                nomeGrupo.setSpacingAfter(6);
                doc.add(nomeGrupo);
                PdfPTable tabela = tabelaPdf(colunas,
                        new float[]{1.8f, 1.0f, 0.9f, 0.9f, 0.9f, 0.9f, 0.7f, 0.9f, 1.4f, 0.9f, 0.8f});
                for (ItemRelatorioManutencaoDTO i : g.itens()) {
                    linhaPdf(tabela, outroEixo(r.agrupamento(), i), rotulo(i.tipo()), rotulo(i.status()),
                            data(i.dataPrevista()), data(i.dataAbertura()), data(i.dataConclusao()),
                            String.valueOf(i.diasParado()), moeda(i.custo()), executor(i), texto(i.numeroOsNf()),
                            rotulo(i.situacaoPrazo()));
                }
                doc.add(tabela);
                doc.add(meta(resumoGrupo(g)));
                doc.add(new Paragraph(" "));
            }
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível gerar o PDF de manutenções.", e);
        }
    }

    private byte[] xlsxManutencoes(RelatorioManutencoesResponseDTO r) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Estilos estilos = new Estilos(wb);

            // Aba 1: uma linha por manutenção, com a coluna Grupo (permite filtrar e somar no Excel).
            String[] colunas = colunasManutencao(r.agrupamento());
            String[] comGrupo = new String[colunas.length + 1];
            comGrupo[0] = "Grupo";
            System.arraycopy(colunas, 0, comGrupo, 1, colunas.length);
            Sheet aba = wb.createSheet("Manutenções");
            aba.setDisplayGridlines(false);
            titulo(aba, estilos, "SGL — Manutenções de Equipamentos", r.geradoEm(), comGrupo.length);
            List<String> filtros = filtros(r);
            int linha = 3;
            for (String filtro : filtros) {
                aba.createRow(linha++).createCell(0).setCellValue(filtro);
            }
            int cabecalho = linha + 1;
            linha = cabecalhoXlsx(aba, estilos, cabecalho, comGrupo);
            for (GrupoRelatorioManutencaoDTO g : r.grupos()) {
                for (ItemRelatorioManutencaoDTO i : g.itens()) {
                    Row row = aba.createRow(linha++);
                    valores(row, g.nome(), outroEixo(r.agrupamento(), i), rotulo(i.tipo()), rotulo(i.status()),
                            data(i.dataPrevista()), data(i.dataAbertura()), data(i.dataConclusao()));
                    row.createCell(7).setCellValue(i.diasParado());
                    numero(row.createCell(8), i.custo(), estilos.moeda);
                    valoresAPartirDe(row, 9, executor(i), texto(i.numeroOsNf()), rotulo(i.situacaoPrazo()));
                }
            }
            if (r.grupos().isEmpty()) {
                aba.createRow(linha++).createCell(0).setCellValue(VAZIO);
            }
            finalizarAba(aba, cabecalho, linha, comGrupo.length);

            // Aba 2: os totais de cada grupo e a linha Total.
            Sheet resumo = wb.createSheet("Resumo por grupo");
            resumo.setDisplayGridlines(false);
            titulo(resumo, estilos, "SGL — Resumo por " + (r.agrupamento() == AgrupamentoRelatorioManutencao.LABORATORIO
                    ? "laboratório" : "equipamento"), r.geradoEm(), COLUNAS_RESUMO.length);
            // Os mesmos filtros da aba de manutenções, para a aba se explicar sozinha.
            int lr = 3;
            for (String filtro : filtros) {
                resumo.createRow(lr++).createCell(0).setCellValue(filtro);
            }
            int cabResumo = lr + 1;
            lr = cabecalhoXlsx(resumo, estilos, cabResumo, COLUNAS_RESUMO);
            for (GrupoRelatorioManutencaoDTO g : r.grupos()) {
                linhaResumo(resumo.createRow(lr++), g, estilos);
            }
            // O autofiltro termina antes da linha Total: ordenar por custo não a mistura aos grupos.
            int fimDosGrupos = lr;
            linhaResumo(resumo.createRow(lr++), r.total(), estilos);
            finalizarAba(resumo, cabResumo, fimDosGrupos, COLUNAS_RESUMO.length);

            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível gerar o XLSX de manutenções.", e);
        }
    }

    private static void linhaResumo(Row row, GrupoRelatorioManutencaoDTO g, Estilos estilos) {
        row.createCell(0).setCellValue(g.nome());
        row.createCell(1).setCellValue(g.quantidade());
        row.createCell(2).setCellValue(g.quantidadePorTipo().getOrDefault(TipoManutencao.PREVENTIVA, 0L));
        row.createCell(3).setCellValue(g.quantidadePorTipo().getOrDefault(TipoManutencao.CORRETIVA, 0L));
        row.createCell(4).setCellValue(g.quantidadePorTipo().getOrDefault(TipoManutencao.CALIBRACAO, 0L));
        row.createCell(5).setCellValue(g.quantidadePorTipo().getOrDefault(TipoManutencao.VERIFICACAO, 0L));
        numero(row.createCell(6), g.custoTotal(), estilos.moeda);
        row.createCell(7).setCellValue(g.diasParado());
        // Percentual nulo = não há preventiva/calibração para comparar: mostra traço, não 0%.
        if (g.percentualNoPrazo() == null) {
            row.createCell(8).setCellValue(TRACO);
        } else {
            row.createCell(8).setCellValue(g.percentualNoPrazo().doubleValue());
        }
    }

    /** Linhas de filtros aplicados, usadas no topo do PDF e do XLSX. */
    private static List<String> filtros(RelatorioManutencoesResponseDTO r) {
        String periodo = r.inicio() == null && r.fim() == null ? "Todo o período"
                : (r.inicio() == null ? "…" : r.inicio().format(DATA)) + " a " + (r.fim() == null ? "…" : r.fim().format(DATA));
        return List.of(
                "Período: " + periodo + "   |   Laboratório: " + laboratorio(r.laboratorioNome())
                        + (r.equipamentoNome() == null ? "" : "   |   Equipamento: " + r.equipamentoNome()),
                "Tipo: " + todos(r.tipo()) + "   |   Status: " + todos(r.status()) + "   |   Prazo: " + todos(r.situacaoPrazo())
                        + "   |   Agrupado por: " + rotulo(r.agrupamento()));
    }

    private static String resumoGrupo(GrupoRelatorioManutencaoDTO g) {
        return "Quantidade: " + g.quantidade() + " · Custo total: " + moeda(g.custoTotal())
                + " · Dias parado: " + g.diasParado() + " · No prazo: " + percentual(g.percentualNoPrazo());
    }

    // =====================================================================
    // Apoio — PDF
    // =====================================================================

    private Document abrirPdf(ByteArrayOutputStream out, String titulo, LocalDateTime geradoEm) {
        Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
        PdfWriter.getInstance(doc, out);
        doc.open();
        adicionarLogo(doc);
        Paragraph p = new Paragraph(titulo, new com.lowagie.text.Font(
                com.lowagie.text.Font.HELVETICA, 17, com.lowagie.text.Font.BOLD, AZUL));
        p.setSpacingAfter(4);
        doc.add(p);
        doc.add(meta("Gerado em: " + geradoEm.format(DATA_HORA)));
        return doc;
    }

    private static Paragraph meta(String texto) {
        return new Paragraph(texto, new com.lowagie.text.Font(
                com.lowagie.text.Font.HELVETICA, 8, com.lowagie.text.Font.NORMAL, new Color(70, 84, 105)));
    }

    private static PdfPTable tabelaPdf(String[] colunas, float[] larguras) {
        PdfPTable tabela = larguras == null ? new PdfPTable(colunas.length) : new PdfPTable(larguras);
        tabela.setWidthPercentage(100);
        tabela.setHeaderRows(1); // repete o cabeçalho em cada página
        for (String c : colunas) {
            PdfPCell cell = new PdfPCell(new Phrase(c, new com.lowagie.text.Font(
                    com.lowagie.text.Font.HELVETICA, 7, com.lowagie.text.Font.BOLD, Color.WHITE)));
            cell.setBackgroundColor(AZUL);
            cell.setPadding(5);
            tabela.addCell(cell);
        }
        return tabela;
    }

    private static void linhaPdf(PdfPTable tabela, String... valores) {
        for (String v : valores) {
            PdfPCell cell = new PdfPCell(new Phrase(v == null ? TRACO : v, new com.lowagie.text.Font(
                    com.lowagie.text.Font.HELVETICA, 6.8f, com.lowagie.text.Font.NORMAL, new Color(45, 55, 72))));
            cell.setPadding(4);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            tabela.addCell(cell);
        }
    }

    /** Sem linhas, a tabela ganha uma célula única "Nenhum registro encontrado.". */
    private static void adicionarOuVazio(Document doc, PdfPTable tabela, boolean vazio, int colunas) {
        if (vazio) {
            PdfPCell cell = new PdfPCell(new Phrase(VAZIO));
            cell.setColspan(colunas);
            cell.setPadding(6);
            tabela.addCell(cell);
        }
        doc.add(tabela);
    }

    private static void adicionarLogo(Document doc) {
        try {
            Image logo = Image.getInstance(new ClassPathResource("relatorios/logo-sgl.png").getInputStream().readAllBytes());
            logo.scaleToFit(90, 40);
            logo.setAlignment(Element.ALIGN_LEFT);
            doc.add(logo);
        } catch (Exception ignorada) {
            // Sem logo o relatório continua útil: não vale falhar a exportação por isso.
        }
    }

    // =====================================================================
    // Apoio — XLSX
    // =====================================================================

    /** Estilos criados uma vez por planilha (o POI limita a quantidade de estilos por arquivo). */
    private static final class Estilos {
        final CellStyle titulo;
        final CellStyle cabecalho;
        final CellStyle moeda;

        Estilos(Workbook wb) {
            titulo = wb.createCellStyle();
            Font ft = wb.createFont();
            ft.setBold(true);
            ft.setFontHeightInPoints((short) 16);
            ft.setColor(IndexedColors.DARK_BLUE.getIndex());
            titulo.setFont(ft);

            cabecalho = wb.createCellStyle();
            Font fc = wb.createFont();
            fc.setBold(true);
            fc.setColor(IndexedColors.WHITE.getIndex());
            cabecalho.setFont(fc);
            cabecalho.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            cabecalho.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            moeda = wb.createCellStyle();
            moeda.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
        }
    }

    private static void titulo(Sheet aba, Estilos estilos, String texto, LocalDateTime geradoEm, int colunas) {
        Row row = aba.createRow(0);
        row.createCell(0).setCellValue(texto);
        row.getCell(0).setCellStyle(estilos.titulo);
        aba.addMergedRegion(new CellRangeAddress(0, 0, 0, Math.max(1, colunas - 1)));
        aba.createRow(1).createCell(0).setCellValue("Gerado em: " + geradoEm.format(DATA_HORA));
    }

    /** Escreve o cabeçalho na linha indicada e devolve a próxima linha livre. */
    private static int cabecalhoXlsx(Sheet aba, Estilos estilos, int linha, String[] colunas) {
        Row row = aba.createRow(linha);
        for (int i = 0; i < colunas.length; i++) {
            row.createCell(i).setCellValue(colunas[i]);
            row.getCell(i).setCellStyle(estilos.cabecalho);
        }
        return linha + 1;
    }

    private static void finalizarAba(Sheet aba, int cabecalho, int proximaLinha, int colunas) {
        for (int i = 0; i < colunas; i++) {
            aba.autoSizeColumn(i);
            aba.setColumnWidth(i, Math.min(aba.getColumnWidth(i) + 700, 16000));
        }
        aba.createFreezePane(0, cabecalho + 1);
        aba.setAutoFilter(new CellRangeAddress(cabecalho, Math.max(cabecalho, proximaLinha - 1), 0, colunas - 1));
    }

    private static void pares(Row row, String... rotuloValor) {
        valores(row, rotuloValor);
    }

    private static void valores(Row row, String... valores) {
        valoresAPartirDe(row, 0, valores);
    }

    private static void valoresAPartirDe(Row row, int coluna, String... valores) {
        for (int i = 0; i < valores.length; i++) {
            row.createCell(coluna + i).setCellValue(valores[i] == null ? TRACO : valores[i]);
        }
    }

    /** Valor numérico de verdade (soma no Excel); custo não informado fica com traço. */
    private static void numero(Cell cell, BigDecimal valor, CellStyle estilo) {
        if (valor == null) {
            cell.setCellValue(TRACO);
            return;
        }
        cell.setCellValue(valor.doubleValue());
        cell.setCellStyle(estilo);
    }

    // =====================================================================
    // Apoio — textos
    // =====================================================================

    private static String laboratorio(String nome) {
        return nome == null ? "Todos os laboratórios" : nome;
    }

    private static String resumoSituacoes(Map<SituacaoEquipamento, Long> porSituacao) {
        return List.of(SituacaoEquipamento.values()).stream()
                .map(s -> rotulo(s) + ": " + porSituacao.getOrDefault(s, 0L))
                .collect(Collectors.joining(" · "));
    }

    private static String executor(ItemRelatorioManutencaoDTO i) {
        if (i.executorTipo() == null) {
            return TRACO;
        }
        String base = rotulo(i.executorTipo());
        return i.empresaExecutora() == null || i.empresaExecutora().isBlank() ? base : base + " — " + i.empresaExecutora();
    }

    private static String moeda(BigDecimal valor) {
        return valor == null ? TRACO : NumberFormat.getCurrencyInstance(PT_BR).format(valor);
    }

    private static String percentual(BigDecimal valor) {
        return valor == null ? TRACO : valor.toPlainString().replace('.', ',') + "%";
    }

    private static String data(LocalDate valor) {
        return valor == null ? TRACO : valor.format(DATA);
    }

    private static String texto(Object valor) {
        if (valor == null) return TRACO;
        String s = String.valueOf(valor);
        return s.isBlank() ? TRACO : s;
    }

    private static String todos(Enum<?> valor) {
        return valor == null ? "Todos" : rotulo(valor);
    }

    /** Rótulos em português para os enums do módulo (os mesmos textos das telas). */
    private static String rotulo(Enum<?> valor) {
        if (valor == null) return TRACO;
        // O projeto compila em Java 17 (sem switch por tipo): por isso a cadeia de instanceof.
        if (valor instanceof SituacaoEquipamento s) {
            return switch (s) {
                case EM_USO -> "Em uso";
                case EM_MANUTENCAO -> "Em manutenção";
                case INATIVO -> "Inativo";
            };
        }
        if (valor instanceof SituacaoPrazo p) {
            return switch (p) {
                case NO_PRAZO -> "No prazo";
                case PROXIMA -> "Próxima";
                case ATRASADA -> "Atrasada";
            };
        }
        if (valor instanceof TipoManutencao t) {
            return switch (t) {
                case PREVENTIVA -> "Preventiva";
                case CORRETIVA -> "Corretiva";
                case CALIBRACAO -> "Calibração";
                case VERIFICACAO -> "Verificação";
            };
        }
        if (valor instanceof StatusManutencao st) {
            return switch (st) {
                case AGENDADA -> "Agendada";
                case ABERTA -> "Aberta";
                case CONCLUIDA -> "Concluída";
                case CANCELADA -> "Cancelada";
            };
        }
        if (valor instanceof ExecutorManutencao e) {
            return e == ExecutorManutencao.INTERNO ? "Interno" : "Externo";
        }
        if (valor instanceof AgrupamentoRelatorioManutencao a) {
            return a == AgrupamentoRelatorioManutencao.LABORATORIO ? "Laboratório" : "Equipamento";
        }
        return valor.name();
    }
}
