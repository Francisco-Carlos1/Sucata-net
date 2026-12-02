package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.StatusPagamento;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PagamentoRequest {
    @NotNull(message = "Situação do pagamento é obrigatória")
    private StatusPagamento statusPagamento;
}
