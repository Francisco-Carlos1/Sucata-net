package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.TipoMovimentacao;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class MovimentacaoRequest {
    @NotNull(message = "Material é obrigatório")
    private Long materialId;

    @NotNull(message = "Tipo de movimentação é obrigatório")
    private TipoMovimentacao tipo;

    @NotNull(message = "Quantidade é obrigatória")
    @DecimalMin(value = "0.01", message = "Quantidade deve ser maior que zero")
    @Digits(integer = 10, fraction = 2, message = "Quantidade deve ter no máximo 2 casas decimais")
    private BigDecimal quantidade;

    /** Preço unitário negociado na compra. Opcional: sem ele, vale o preço de referência do material. */
    @DecimalMin(value = "0.0", message = "Preço não pode ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Preço deve ter no máximo 2 casas decimais")
    private BigDecimal precoUnitario;

    @Size(max = 500, message = "Observação deve ter no máximo 500 caracteres")
    private String observacao;
}
