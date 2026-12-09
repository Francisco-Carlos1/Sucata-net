package com.sucatanet.api.infrastructure.export;

import com.sucatanet.api.application.dto.PosicaoEstoqueResponse;
import com.sucatanet.api.application.dto.RelatorioMovimentacoesResponse;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Gera os relatórios em Excel (.xlsx). As larguras de coluna são fixas de propósito:
 * o ajuste automático do POI depende de fontes do sistema, ausentes no container Alpine.
 */
@Service
@RequiredArgsConstructor
public class ExcelExportService {

    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final FusoHorario fuso;

    public byte[] relatorioMovimentacoes(RelatorioMovimentacoesResponse r) {
        boolean compras = r.getTipo() == TipoMovimentacao.ENTRADA;
        String titulo = compras ? "Relatório de Compras" : "Relatório de Saídas";

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Estilos e = new Estilos(wb);

            // ─── Aba 1: resumo por material ───
            Sheet resumo = wb.createSheet("Resumo");
            int linha = cabecalho(resumo, e, titulo, new String[]{
                    "Período: " + periodo(r.getInicio(), r.getFim()),
                    "Material: " + (r.getMaterialNome() != null ? r.getMaterialNome() : "Todos"),
                    "Gerado em: " + DATA_HORA_BR.format(fuso.paraLocal(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC)))
            });

            String[] colsResumo = compras
                    ? new String[]{"Material", "Unidade", "Compras", "Quantidade", "Preço médio pago", "Valor pago", "Custo médio atual"}
                    : new String[]{"Material", "Unidade", "Saídas", "Quantidade", "Custo médio atual"};
            linha = linhaTitulos(resumo, e, linha, colsResumo);
            int primeiraLinhaDados = linha;
            for (RelatorioMovimentacoesResponse.ResumoMaterial m : r.getResumo()) {
                Row row = resumo.createRow(linha++);
                texto(row, 0, m.getMaterialNome(), e.texto);
                texto(row, 1, unidade(m.getUnidadeMedida()), e.texto);
                numero(row, 2, m.getMovimentacoes(), e.inteiro);
                numero(row, 3, m.getQuantidade(), e.decimal);
                if (compras) {
                    numero(row, 4, m.getPrecoMedio(), e.moeda);
                    numero(row, 5, m.getValorTotal(), e.moeda);
                    numero(row, 6, m.getCustoMedioAtual(), e.moeda);
                } else {
                    numero(row, 4, m.getCustoMedioAtual(), e.moeda);
                }
            }
            Row total = resumo.createRow(linha);
            texto(total, 0, "Total", e.totalTexto);
            texto(total, 1, totalUnidades(r), e.totalTexto);
            numero(total, 2, r.getTotalMovimentacoes(), e.totalInteiro);
            if (compras) {
                for (int c : new int[]{3, 4, 6}) texto(total, c, "", e.totalTexto);
                numero(total, 5, r.getValorTotal(), e.totalMoeda);
            } else {
                for (int c : new int[]{3, 4}) texto(total, c, "", e.totalTexto);
            }
            larguras(resumo, compras ? new int[]{28, 10, 10, 14, 18, 16, 18} : new int[]{28, 10, 10, 14, 18});
            if (r.getResumo().isEmpty()) {
                resumo.createRow(primeiraLinhaDados).createCell(0)
                        .setCellValue(compras ? "Nenhuma compra no período." : "Nenhuma saída no período.");
            }

            // ─── Aba 2: cada movimentação ───
            Sheet detalhe = wb.createSheet(compras ? "Compras" : "Saídas");
            String[] colsDetalhe = compras
                    ? new String[]{"Data/Hora", "Compra nº", "Vendedor", "Material", "Quantidade", "Unidade",
                                   "Preço pago", "Total", "Pagamento", "Registrado por", "Observação"}
                    : new String[]{"Data/Hora", "Material", "Quantidade", "Unidade", "Registrado por", "Observação"};
            linha = linhaTitulos(detalhe, e, 0, colsDetalhe);
            for (RelatorioMovimentacoesResponse.Item i : r.getItens()) {
                Row row = detalhe.createRow(linha++);
                int c = 0;
                dataHora(row, c++, i.getDataHora(), e.dataHora);
                if (compras) {
                    numero(row, c++, i.getCompraId(), e.inteiro);
                    texto(row, c++, i.getVendedorNome(), e.texto);
                }
                texto(row, c++, i.getMaterialNome(), e.texto);
                numero(row, c++, i.getQuantidade(), e.decimal);
                texto(row, c++, unidade(i.getUnidadeMedida()), e.texto);
                if (compras) {
                    numero(row, c++, i.getPrecoUnitario(), e.moeda);
                    numero(row, c++, i.getValorTotal(), e.moeda);
                    texto(row, c++, i.getSituacaoPagamento(), e.texto);
                }
                texto(row, c++, i.getUsuarioNome(), e.texto);
                texto(row, c, i.getObservacao(), e.texto);
            }
            if (compras && !r.getItens().isEmpty()) {
                Row t = detalhe.createRow(linha);
                for (int c = 0; c < colsDetalhe.length; c++) texto(t, c, "", e.totalTexto);
                texto(t, 0, "Total", e.totalTexto);
                numero(t, 7, r.getValorTotal(), e.totalMoeda);
            }
            detalhe.createFreezePane(0, 1);
            if (!r.getItens().isEmpty()) {
                detalhe.setAutoFilter(new CellRangeAddress(0, r.getItens().size(), 0, colsDetalhe.length - 1));
            }
            larguras(detalhe, compras ? new int[]{17, 10, 22, 24, 12, 9, 13, 14, 12, 20, 36} : new int[]{17, 24, 12, 9, 20, 36});

            return gravar(wb);
        } catch (IOException ex) {
            throw new UncheckedIOException("Erro ao gerar Excel", ex);
        }
    }

    public byte[] posicaoEstoque(PosicaoEstoqueResponse r) {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Estilos e = new Estilos(wb);
            Sheet s = wb.createSheet("Estoque");
            int linha = cabecalho(s, e, "Posição do Estoque", new String[]{
                    "Posição em: " + DATA_HORA_BR.format(fuso.paraLocal(
                            java.time.LocalDateTime.ofInstant(r.getGeradoEm(), java.time.ZoneOffset.UTC)))
            });
            linha = linhaTitulos(s, e, linha, new String[]{
                    "Material", "Unidade", "Quantidade", "Estoque mínimo", "Custo médio", "Valor em estoque", "Situação"});
            for (PosicaoEstoqueResponse.Item i : r.getItens()) {
                Row row = s.createRow(linha++);
                texto(row, 0, i.getMaterialNome(), e.texto);
                texto(row, 1, unidade(i.getUnidadeMedida()), e.texto);
                numero(row, 2, i.getQuantidade(), e.decimal);
                numero(row, 3, i.getEstoqueMinimo(), e.decimal);
                numero(row, 4, i.getCustoMedio(), e.moeda);
                numero(row, 5, i.getValorEstoque(), e.moeda);
                texto(row, 6, i.isEmAlerta() ? "Abaixo do mínimo" : "OK", i.isEmAlerta() ? e.alerta : e.texto);
            }
            Row t = s.createRow(linha);
            for (int c = 0; c < 7; c++) texto(t, c, "", e.totalTexto);
            texto(t, 0, "Total (" + r.getTotalMateriais() + " materiais)", e.totalTexto);
            numero(t, 5, r.getValorTotal(), e.totalMoeda);
            larguras(s, new int[]{28, 10, 14, 16, 14, 18, 18});
            return gravar(wb);
        } catch (IOException ex) {
            throw new UncheckedIOException("Erro ao gerar Excel", ex);
        }
    }

    // ─── Nomes de arquivo ───

    public static String nomeArquivoMovimentacoes(RelatorioMovimentacoesResponse r) {
        String prefixo = r.getTipo() == TipoMovimentacao.ENTRADA ? "compras" : "saidas";
        return r.getInicio().equals(r.getFim())
                ? prefixo + "_" + r.getInicio() + ".xlsx"
                : prefixo + "_" + r.getInicio() + "_a_" + r.getFim() + ".xlsx";
    }

    public String nomeArquivoEstoque() {
        return "estoque_" + fuso.hoje() + ".xlsx";
    }

    // ─── Auxiliares ───

    private int cabecalho(Sheet s, Estilos e, String titulo, String[] linhas) {
        Row t = s.createRow(0);
        texto(t, 0, "SUCATA.net — " + titulo, e.titulo);
        int i = 1;
        for (String l : linhas) {
            texto(s.createRow(i++), 0, l, e.subtitulo);
        }
        return i + 1; // uma linha em branco antes da tabela
    }

    private int linhaTitulos(Sheet s, Estilos e, int linha, String[] titulos) {
        Row row = s.createRow(linha);
        for (int c = 0; c < titulos.length; c++) {
            texto(row, c, titulos[c], e.cabecalho);
        }
        return linha + 1;
    }

    private void dataHora(Row row, int col, Instant instante, CellStyle estilo) {
        Cell cell = row.createCell(col);
        if (instante != null) {
            cell.setCellValue(fuso.paraLocal(java.time.LocalDateTime.ofInstant(instante, java.time.ZoneOffset.UTC)));
        }
        cell.setCellStyle(estilo);
    }

    private static void texto(Row row, int col, String valor, CellStyle estilo) {
        Cell cell = row.createCell(col);
        cell.setCellValue(valor == null ? "" : valor);
        cell.setCellStyle(estilo);
    }

    private static void numero(Row row, int col, Number valor, CellStyle estilo) {
        Cell cell = row.createCell(col);
        if (valor != null) {
            cell.setCellValue(valor instanceof BigDecimal bd ? bd.doubleValue() : valor.doubleValue());
        }
        cell.setCellStyle(estilo);
    }

    private static void larguras(Sheet s, int[] caracteres) {
        for (int c = 0; c < caracteres.length; c++) {
            s.setColumnWidth(c, caracteres[c] * 256);
        }
    }

    private static String unidade(String unidadeMedida) {
        return "KG".equals(unidadeMedida) ? "kg" : "un";
    }

    private static String totalUnidades(RelatorioMovimentacoesResponse r) {
        StringBuilder sb = new StringBuilder();
        if (r.getTotalKg() != null && r.getTotalKg().signum() > 0) sb.append(r.getTotalKg().stripTrailingZeros().toPlainString()).append(" kg");
        if (r.getTotalUn() != null && r.getTotalUn().signum() > 0) {
            if (sb.length() > 0) sb.append(" + ");
            sb.append(r.getTotalUn().stripTrailingZeros().toPlainString()).append(" un");
        }
        return sb.toString();
    }

    private static String periodo(LocalDate inicio, LocalDate fim) {
        return inicio.equals(fim) ? DATA_BR.format(inicio) : DATA_BR.format(inicio) + " a " + DATA_BR.format(fim);
    }

    private static byte[] gravar(XSSFWorkbook wb) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        wb.write(out);
        return out.toByteArray();
    }

    /** Estilos compartilhados de uma planilha. */
    private static final class Estilos {
        final CellStyle titulo, subtitulo, cabecalho, texto, alerta, inteiro, decimal, moeda, dataHora,
                totalTexto, totalInteiro, totalMoeda;

        Estilos(XSSFWorkbook wb) {
            short fmtMoeda = wb.createDataFormat().getFormat("\"R$\" #,##0.00");
            short fmtDecimal = wb.createDataFormat().getFormat("#,##0.00");
            short fmtInteiro = wb.createDataFormat().getFormat("0");
            short fmtDataHora = wb.createDataFormat().getFormat("dd/mm/yyyy hh:mm");

            Font negrito = wb.createFont();
            negrito.setBold(true);
            Font fonteTitulo = wb.createFont();
            fonteTitulo.setBold(true);
            fonteTitulo.setFontHeightInPoints((short) 14);
            Font fonteCinza = wb.createFont();
            fonteCinza.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
            Font fonteAlerta = wb.createFont();
            fonteAlerta.setBold(true);
            fonteAlerta.setColor(IndexedColors.DARK_RED.getIndex());

            titulo = wb.createCellStyle();
            titulo.setFont(fonteTitulo);
            subtitulo = wb.createCellStyle();
            subtitulo.setFont(fonteCinza);

            cabecalho = wb.createCellStyle();
            cabecalho.setFont(negrito);
            cabecalho.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            cabecalho.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            cabecalho.setBorderBottom(BorderStyle.THIN);

            texto = wb.createCellStyle();
            alerta = wb.createCellStyle();
            alerta.setFont(fonteAlerta);
            inteiro = comFormato(wb, fmtInteiro, null);
            decimal = comFormato(wb, fmtDecimal, null);
            moeda = comFormato(wb, fmtMoeda, null);
            dataHora = comFormato(wb, fmtDataHora, null);

            totalTexto = comFormato(wb, (short) 0, negrito);
            totalTexto.setBorderTop(BorderStyle.THIN);
            totalInteiro = comFormato(wb, fmtInteiro, negrito);
            totalInteiro.setBorderTop(BorderStyle.THIN);
            totalMoeda = comFormato(wb, fmtMoeda, negrito);
            totalMoeda.setBorderTop(BorderStyle.THIN);
        }

        private static CellStyle comFormato(XSSFWorkbook wb, short formato, Font fonte) {
            CellStyle s = wb.createCellStyle();
            s.setDataFormat(formato);
            if (fonte != null) s.setFont(fonte);
            return s;
        }
    }
}
