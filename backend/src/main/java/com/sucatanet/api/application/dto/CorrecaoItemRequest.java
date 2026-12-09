package com.sucatanet.api.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/** Peso e preço corretos de um item de compra. */
@Data
public class CorrecaoItemRequest {

    @NotNull(message = "Quantidade é obrigatória")
    @DecimalMin(value = "0.01", message = "Quantidade deve ser maior que zero")
    @Digits(integer = 10, fraction = 2, message = "Quantidade deve ter no máximo 2 casas decimais")
    private BigDecimal quantidade;

    @NotNull(message = "Preço é obrigatório")
    @DecimalMin(value = "0.0", message = "Preço não pode ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Preço deve ter no máximo 2 casas decimais")
    private BigDecimal precoUnitario;

    @Size(max = 200, message = "Motivo deve ter no máximo 200 caracteres")
    private String motivo;
}
