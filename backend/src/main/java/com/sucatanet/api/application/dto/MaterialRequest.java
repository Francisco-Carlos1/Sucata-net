package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.UnidadeMedida;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class MaterialRequest {
    @NotBlank(message = "Nome do material é obrigatório")
    @Size(max = 100, message = "Nome deve ter no máximo 100 caracteres")
    private String nome;

    @NotNull(message = "Unidade de medida é obrigatória")
    private UnidadeMedida unidadeMedida;

    @NotNull(message = "Estoque mínimo é obrigatório")
    @DecimalMin(value = "0.0", message = "Estoque mínimo não pode ser negativo")
    private BigDecimal estoqueMinimo;

    @NotNull(message = "Preço é obrigatório")
    @DecimalMin(value = "0.0", message = "Preço não pode ser negativo")
    private BigDecimal preco;
}
