package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.dto.MovimentacaoRequest;
import com.sucatanet.api.application.dto.MovimentacaoResponse;
import com.sucatanet.api.application.service.MovimentacaoService;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/movimentacoes")
@RequiredArgsConstructor
@Tag(name = "Movimentações", description = "Registro e consulta de movimentações de estoque")
public class MovimentacaoController {

    private final MovimentacaoService movimentacaoService;

    @PostMapping
    @Operation(summary = "Registrar movimentação",
            description = "Registra entrada, saída ou ajuste de estoque. Movimentações são imutáveis.")
    public ResponseEntity<MovimentacaoResponse> registrar(
            @Valid @RequestBody MovimentacaoRequest request) {
        MovimentacaoResponse response = movimentacaoService.registrar(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Listar movimentações",
            description = "Lista movimentações com filtros opcionais e paginação")
    public ResponseEntity<Page<MovimentacaoResponse>> listar(
            @RequestParam(required = false) Long materialId,
            @RequestParam(required = false) TipoMovimentacao tipo,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dataInicio,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dataFim,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(
                movimentacaoService.listar(materialId, tipo, dataInicio, dataFim, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe de movimentação")
    public ResponseEntity<MovimentacaoResponse> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(movimentacaoService.buscarPorId(id));
    }
}
