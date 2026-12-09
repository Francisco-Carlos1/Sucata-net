package com.sucatanet.api.infrastructure.export;

import com.sucatanet.api.application.dto.PosicaoEstoqueResponse;
import com.sucatanet.api.application.dto.RelatorioMovimentacoesResponse;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Gera as planilhas e lê de volta, conferindo abas, valores e datas no horário de Brasília. */
class ExcelExportServiceTest {

    private final FusoHorario fuso = new FusoHorario(ZoneId.of("America/Sao_Paulo"),
            Clock.fixed(Instant.parse("2026-12-02T15:00:00Z"), ZoneOffset.UTC));
    private final ExcelExportService service = new ExcelExportService(fuso);

    private static Workbook ler(byte[] xlsx) throws Exception {
        return new XSSFWorkbook(new ByteArrayInputStream(xlsx));
    }

    private static Row linhaQueComecaCom(Sheet s, String texto) {
        for (Row r : s) {
            if (r.getCell(0) != null && texto.equals(r.getCell(0).toString())) return r;
        }
        throw new AssertionError("Linha não encontrada: " + texto);
    }

    private RelatorioMovimentacoesResponse compras() {
        return RelatorioMovimentacoesResponse.builder()
                .tipo(TipoMovimentacao.ENTRADA)
                .inicio(LocalDate.of(2026, 12, 2)).fim(LocalDate.of(2026, 12, 2))
                .totalMovimentacoes(2).totalMateriais(1)
                .totalKg(new BigDecimal("150")).totalUn(BigDecimal.ZERO)
                .valorTotal(new BigDecimal("1650.00"))
                .resumo(List.of(RelatorioMovimentacoesResponse.ResumoMaterial.builder()
                        .materialId(1L).materialNome("Cobre").unidadeMedida("KG")
                        .quantidade(new BigDecimal("150")).movimentacoes(2)
                        .valorTotal(new BigDecimal("1650.00")).precoMedio(new BigDecimal("11.00"))
                        .custoMedioAtual(new BigDecimal("11.25")).build()))
                .itens(List.of(
                        RelatorioMovimentacoesResponse.Item.builder().id(1L)
                                .dataHora(Instant.parse("2026-12-02T12:05:00Z"))
                                .materialNome("Cobre").unidadeMedida("KG").quantidade(new BigDecimal("100"))
                                .precoUnitario(new BigDecimal("10.00")).valorTotal(new BigDecimal("1000.00"))
                                .usuarioNome("Operador").observacao("Lote do pátio")
                                .compraId(12L).vendedorNome("João").situacaoPagamento("Não pago").build(),
                        RelatorioMovimentacoesResponse.Item.builder().id(2L)
                                .dataHora(Instant.parse("2026-12-02T14:40:00Z"))
                                .materialNome("Cobre").unidadeMedida("KG").quantidade(new BigDecimal("50"))
                                .precoUnitario(new BigDecimal("13.00")).valorTotal(new BigDecimal("650.00"))
                                .usuarioNome("Admin").build()))
                .build();
    }

    @Test
    void relatorioDeComprasTemResumoEListaDetalhada() throws Exception {
        RelatorioMovimentacoesResponse r = compras();

        try (Workbook wb = ler(service.relatorioMovimentacoes(r))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(2);
            Sheet resumo = wb.getSheet("Resumo");
            assertThat(resumo.getRow(0).getCell(0).getStringCellValue()).contains("Relatório de Compras");
            assertThat(resumo.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Período: 02/12/2026");

            Row cobre = linhaQueComecaCom(resumo, "Cobre");
            assertThat(cobre.getCell(3).getNumericCellValue()).isEqualTo(150.0);
            assertThat(cobre.getCell(4).getNumericCellValue()).isEqualTo(11.0);
            assertThat(cobre.getCell(5).getNumericCellValue()).isEqualTo(1650.0);
            assertThat(linhaQueComecaCom(resumo, "Total").getCell(5).getNumericCellValue()).isEqualTo(1650.0);

            Sheet detalhe = wb.getSheet("Compras");
            assertThat(detalhe.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Data/Hora");
            // 12:05 UTC = 09:05 em Brasília
            assertThat(detalhe.getRow(1).getCell(0).getLocalDateTimeCellValue())
                    .isEqualTo(LocalDateTime.of(2026, 12, 2, 9, 5));
            Row primeira = detalhe.getRow(1);
            assertThat(primeira.getCell(1).getNumericCellValue()).isEqualTo(12.0);
            assertThat(primeira.getCell(2).getStringCellValue()).isEqualTo("João");
            assertThat(primeira.getCell(7).getNumericCellValue()).isEqualTo(1000.0);
            assertThat(primeira.getCell(8).getStringCellValue()).isEqualTo("Não pago");
            assertThat(primeira.getCell(10).getStringCellValue()).isEqualTo("Lote do pátio");
            assertThat(linhaQueComecaCom(detalhe, "Total").getCell(7).getNumericCellValue()).isEqualTo(1650.0);
        }
        assertThat(ExcelExportService.nomeArquivoMovimentacoes(r)).isEqualTo("compras_2026-12-02.xlsx");
    }

    @Test
    void relatorioDeSaidasNaoTemColunasDeValor() throws Exception {
        RelatorioMovimentacoesResponse r = compras();
        r.setTipo(TipoMovimentacao.SAIDA);
        r.setFim(LocalDate.of(2026, 12, 3));

        try (Workbook wb = ler(service.relatorioMovimentacoes(r))) {
            Sheet detalhe = wb.getSheet("Saídas");
            assertThat(detalhe).isNotNull();
            assertThat(detalhe.getRow(0).getLastCellNum()).isEqualTo((short) 6);
        }
        assertThat(ExcelExportService.nomeArquivoMovimentacoes(r)).isEqualTo("saidas_2026-12-02_a_2026-12-03.xlsx");
    }

    @Test
    void periodoSemMovimentacoesGeraPlanilhaComAviso() throws Exception {
        RelatorioMovimentacoesResponse r = compras();
        r.setResumo(List.of());
        r.setItens(List.of());
        r.setTotalMovimentacoes(0);
        r.setValorTotal(BigDecimal.ZERO);

        try (Workbook wb = ler(service.relatorioMovimentacoes(r))) {
            assertThat(linhaQueComecaCom(wb.getSheet("Resumo"), "Nenhuma compra no período.")).isNotNull();
        }
    }

    @Test
    void posicaoDoEstoqueMarcaAlertas() throws Exception {
        PosicaoEstoqueResponse r = PosicaoEstoqueResponse.builder()
                .geradoEm(Instant.parse("2026-12-02T15:00:00Z"))
                .totalMateriais(2).totalEmAlerta(1).valorTotal(new BigDecimal("1364.00"))
                .itens(List.of(
                        PosicaoEstoqueResponse.Item.builder().materialNome("Cobre").unidadeMedida("KG")
                                .quantidade(new BigDecimal("120")).estoqueMinimo(new BigDecimal("20"))
                                .custoMedio(new BigDecimal("11.25")).valorEstoque(new BigDecimal("1350.00")).build(),
                        PosicaoEstoqueResponse.Item.builder().materialNome("Latas").unidadeMedida("UN")
                                .quantidade(new BigDecimal("40")).estoqueMinimo(new BigDecimal("50"))
                                .custoMedio(new BigDecimal("0.35")).valorEstoque(new BigDecimal("14.00"))
                                .emAlerta(true).build()))
                .build();

        try (Workbook wb = ler(service.posicaoEstoque(r))) {
            Sheet s = wb.getSheet("Estoque");
            assertThat(s.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Posição em: 02/12/2026 12:00");
            assertThat(linhaQueComecaCom(s, "Latas").getCell(6).getStringCellValue()).isEqualTo("Abaixo do mínimo");
            assertThat(linhaQueComecaCom(s, "Cobre").getCell(6).getStringCellValue()).isEqualTo("OK");
            assertThat(linhaQueComecaCom(s, "Total (2 materiais)").getCell(5).getNumericCellValue()).isEqualTo(1364.0);
        }
        assertThat(service.nomeArquivoEstoque()).isEqualTo("estoque_2026-12-02.xlsx");
    }
}
