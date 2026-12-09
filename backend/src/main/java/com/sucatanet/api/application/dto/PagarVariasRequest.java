package com.sucatanet.api.application.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class PagarVariasRequest {
    @NotEmpty(message = "Escolha pelo menos uma compra")
    @Size(max = 200, message = "No máximo 200 compras de uma vez")
    private List<@NotNull Long> compraIds;
}
