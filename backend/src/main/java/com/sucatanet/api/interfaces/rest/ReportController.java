package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.dto.MessageResponse;
import com.sucatanet.api.application.dto.ReportResponse;
import com.sucatanet.api.application.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/relatorios")
@RequiredArgsConstructor
@Tag(name = "Relatórios", description = "Endpoints de geração de relatórios")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/compras")
    @Operation(summary = "Relatório de compras", description = "Retorna o relatório de compras/entradas agregadas por material para o período selecionado (SEMANA ou MES)")
    public ResponseEntity<?> getRelatorioCompras(@RequestParam(defaultValue = "SEMANA") String periodo) {
        try {
            ReportResponse relatorio = reportService.getRelatorioCompras(periodo);
            return ResponseEntity.ok(relatorio);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        }
    }
}
