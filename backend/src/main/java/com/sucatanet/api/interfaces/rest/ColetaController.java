package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.dto.ColetaRequest;
import com.sucatanet.api.application.dto.ColetaResponse;
import com.sucatanet.api.application.dto.ColetaStatusRequest;
import com.sucatanet.api.application.service.ColetaService;
import com.sucatanet.api.domain.model.StatusColeta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coletas")
@RequiredArgsConstructor
@Tag(name = "Coletas", description = "Coletas de material a fazer no endereço do cliente")
public class ColetaController {

    private final ColetaService coletaService;

    @PostMapping
    @Operation(summary = "Cadastrar coleta")
    public ResponseEntity<ColetaResponse> cadastrar(@Valid @RequestBody ColetaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(coletaService.cadastrar(request));
    }

    @GetMapping
    @Operation(summary = "Listar coletas",
            description = "As a fazer primeiro (mais antigas antes), depois as feitas. Até 500 coletas.")
    public ResponseEntity<List<ColetaResponse>> listar(@RequestParam(required = false) String busca,
                                                       @RequestParam(required = false) StatusColeta status) {
        return ResponseEntity.ok(coletaService.listar(busca, status));
    }

    @GetMapping("/pendentes")
    @Operation(summary = "Quantidade de coletas a fazer")
    public ResponseEntity<Map<String, Long>> pendentes() {
        return ResponseEntity.ok(Map.of("quantidade", coletaService.pendentes()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe da coleta")
    public ResponseEntity<ColetaResponse> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(coletaService.buscarPorId(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Alterar coleta")
    public ResponseEntity<ColetaResponse> atualizar(@PathVariable Long id, @Valid @RequestBody ColetaRequest request) {
        return ResponseEntity.ok(coletaService.atualizar(id, request));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Marcar como feita ou a fazer")
    public ResponseEntity<ColetaResponse> status(@PathVariable Long id, @Valid @RequestBody ColetaStatusRequest request) {
        return ResponseEntity.ok(coletaService.alterarStatus(id, request.getStatus()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir coleta")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        coletaService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
