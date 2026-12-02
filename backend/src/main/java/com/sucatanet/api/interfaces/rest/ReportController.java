package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.dto.PosicaoEstoqueResponse;
import com.sucatanet.api.application.dto.RelatorioMovimentacoesResponse;
import com.sucatanet.api.application.service.ReportService;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.infrastructure.export.ExcelExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/relatorios")
@RequiredArgsConstructor
@Tag(name = "Relatórios", description = "Relatórios de compras, saídas e posição do estoque, com exportação para Excel")
public class ReportController {

    static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportService reportService;
    private final ExcelExportService excelExportService;

    @GetMapping("/movimentacoes")
    @Operation(summary = "Compras ou saídas de um período",
            description = "Resumo por material e lista de cada movimentação. Datas no horário de Brasília, "
                    + "ambas inclusive; sem datas, usa o dia de hoje.")
    public ResponseEntity<RelatorioMovimentacoesResponse> movimentacoes(
            @Parameter(description = "ENTRADA (compras) ou SAIDA") @RequestParam(defaultValue = "ENTRADA") TipoMovimentacao tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long materialId) {
        return ResponseEntity.ok(reportService.gerarRelatorioMovimentacoes(tipo, inicio, fim, materialId));
    }

    @GetMapping("/movimentacoes/excel")
    @Operation(summary = "Exportar compras ou saídas para Excel", description = "Mesmos filtros do relatório; gera um .xlsx")
    public ResponseEntity<byte[]> movimentacoesExcel(
            @RequestParam(defaultValue = "ENTRADA") TipoMovimentacao tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long materialId) {
        RelatorioMovimentacoesResponse r = reportService.gerarRelatorioMovimentacoes(tipo, inicio, fim, materialId);
        return arquivo(excelExportService.relatorioMovimentacoes(r), ExcelExportService.nomeArquivoMovimentacoes(r));
    }

    @GetMapping("/estoque")
    @Operation(summary = "Posição do estoque", description = "Quantidade, custo médio e valor de cada material ativo")
    public ResponseEntity<PosicaoEstoqueResponse> estoque() {
        return ResponseEntity.ok(reportService.gerarPosicaoEstoque());
    }

    @GetMapping("/estoque/excel")
    @Operation(summary = "Exportar posição do estoque para Excel")
    public ResponseEntity<byte[]> estoqueExcel() {
        return arquivo(excelExportService.posicaoEstoque(reportService.gerarPosicaoEstoque()),
                excelExportService.nomeArquivoEstoque());
    }

    private static ResponseEntity<byte[]> arquivo(byte[] conteudo, String nome) {
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nome).build().toString())
                .body(conteudo);
    }
}
