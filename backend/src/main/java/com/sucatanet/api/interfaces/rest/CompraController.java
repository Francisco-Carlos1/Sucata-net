package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.dto.CancelamentoRequest;
import com.sucatanet.api.application.dto.CompraRequest;
import com.sucatanet.api.application.dto.CompraResponse;
import com.sucatanet.api.application.dto.ComprasPendentesResponse;
import com.sucatanet.api.application.dto.CorrecaoItemRequest;
import com.sucatanet.api.application.dto.PagamentoRequest;
import com.sucatanet.api.application.dto.PagarVariasRequest;
import com.sucatanet.api.application.dto.PendenciaVendedor;
import com.sucatanet.api.application.dto.UltimoPreco;
import com.sucatanet.api.application.dto.VendedorSugestao;
import com.sucatanet.api.application.service.CompraService;
import com.sucatanet.api.domain.model.FormaPagamento;
import com.sucatanet.api.domain.model.StatusPagamento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
@Tag(name = "Compras", description = "Compras de material: itens, pagamento ao vendedor e cancelamento")
public class CompraController {

    private final CompraService compraService;

    @PostMapping
    @Operation(summary = "Registrar compra",
            description = "Registra a compra e uma entrada de estoque por material, com o preço negociado.")
    public ResponseEntity<CompraResponse> registrar(@Valid @RequestBody CompraRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(compraService.registrar(request));
    }

    @GetMapping
    @Operation(summary = "Listar compras",
            description = "Filtros opcionais; datas no horário de Brasília (inclusive). Até 500 compras, mais recentes primeiro.")
    public ResponseEntity<List<CompraResponse>> listar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long materialId,
            @RequestParam(required = false) FormaPagamento formaPagamento,
            @RequestParam(required = false) StatusPagamento statusPagamento,
            @RequestParam(defaultValue = "false") boolean canceladas) {
        return ResponseEntity.ok(compraService.listar(busca, inicio, fim, materialId,
                formaPagamento, statusPagamento, canceladas));
    }

    @GetMapping("/pendentes")
    @Operation(summary = "Total a pagar", description = "Quantidade e valor das compras ainda não pagas")
    public ResponseEntity<ComprasPendentesResponse> pendentes() {
        return ResponseEntity.ok(compraService.pendentes());
    }

    @GetMapping("/pendentes/vendedores")
    @Operation(summary = "A pagar por vendedor", description = "Compras não pagas agrupadas por vendedor")
    public ResponseEntity<List<PendenciaVendedor>> pendentesPorVendedor() {
        return ResponseEntity.ok(compraService.pendentesPorVendedor());
    }

    @PostMapping("/pagar")
    @Operation(summary = "Marcar várias compras como pagas")
    public ResponseEntity<List<CompraResponse>> pagarVarias(@Valid @RequestBody PagarVariasRequest request) {
        return ResponseEntity.ok(compraService.pagarVarias(request.getCompraIds()));
    }

    @GetMapping("/ultimos-precos")
    @Operation(summary = "Último preço pago por material",
            description = "Com 'vendedor', traz também o último preço pago a esse vendedor")
    public ResponseEntity<List<UltimoPreco>> ultimosPrecos(@RequestParam(required = false) String vendedor) {
        return ResponseEntity.ok(compraService.ultimosPrecos(vendedor));
    }

    @GetMapping("/vendedores")
    @Operation(summary = "Vendedores já usados", description = "Para sugerir nome e chave Pix na nova compra")
    public ResponseEntity<List<VendedorSugestao>> vendedores() {
        return ResponseEntity.ok(compraService.vendedores());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe da compra")
    public ResponseEntity<CompraResponse> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(compraService.buscarPorId(id));
    }

    @PatchMapping("/{id}/pagamento")
    @Operation(summary = "Marcar como pago ou não pago")
    public ResponseEntity<CompraResponse> pagamento(@PathVariable Long id,
                                                    @Valid @RequestBody PagamentoRequest request) {
        return ResponseEntity.ok(compraService.alterarPagamento(id, request.getStatusPagamento()));
    }

    @PutMapping("/{id}/itens/{movimentacaoId}")
    @Operation(summary = "Corrigir item da compra",
            description = "Corrige peso e/ou preço de um item. Estoque e custo médio mudam pela diferença; o histórico é mantido.")
    public ResponseEntity<CompraResponse> corrigirItem(@PathVariable Long id, @PathVariable Long movimentacaoId,
                                                       @Valid @RequestBody CorrecaoItemRequest request) {
        return ResponseEntity.ok(compraService.corrigirItem(id, movimentacaoId, request));
    }

    @PostMapping("/{id}/cancelar")
    @Operation(summary = "Cancelar compra",
            description = "Devolve o estoque e desfaz o custo médio. A compra fica no histórico como cancelada.")
    public ResponseEntity<CompraResponse> cancelar(@PathVariable Long id,
                                                   @Valid @RequestBody(required = false) CancelamentoRequest request) {
        return ResponseEntity.ok(compraService.cancelar(id, request != null ? request.getMotivo() : null));
    }
}
