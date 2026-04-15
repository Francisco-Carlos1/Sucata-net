package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.dto.MaterialRequest;
import com.sucatanet.api.application.dto.MaterialResponse;
import com.sucatanet.api.application.service.MaterialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/materiais")
@RequiredArgsConstructor
@Tag(name = "Materiais", description = "CRUD de materiais recicláveis")
public class MaterialController {

    private final MaterialService materialService;

    @GetMapping
    @Operation(summary = "Listar materiais", description = "Lista materiais ativos com busca opcional por nome")
    public ResponseEntity<List<MaterialResponse>> listar(
            @RequestParam(required = false) String busca) {
        return ResponseEntity.ok(materialService.listar(busca));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar material por ID")
    public ResponseEntity<MaterialResponse> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(materialService.buscarPorId(id));
    }

    @PostMapping
    @Operation(summary = "Cadastrar material", description = "Apenas ADMIN")
    public ResponseEntity<MaterialResponse> criar(@Valid @RequestBody MaterialRequest request) {
        MaterialResponse response = materialService.criar(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar material", description = "Apenas ADMIN")
    public ResponseEntity<MaterialResponse> atualizar(
            @PathVariable Long id,
            @Valid @RequestBody MaterialRequest request) {
        return ResponseEntity.ok(materialService.atualizar(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Desativar material", description = "Apenas ADMIN. Desativa se tem movimentações, exclui se não tem.")
    public ResponseEntity<Void> desativar(@PathVariable Long id) {
        materialService.desativar(id);
        return ResponseEntity.noContent().build();
    }
}
