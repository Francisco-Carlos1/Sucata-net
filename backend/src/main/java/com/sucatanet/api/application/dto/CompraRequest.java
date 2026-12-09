package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.FormaPagamento;
import com.sucatanet.api.domain.model.StatusPagamento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class CompraRequest {

    @Size(max = 120, message = "Nome do vendedor deve ter no máximo 120 caracteres")
    private String vendedorNome;

    @Size(max = 140, message = "Chave Pix deve ter no máximo 140 caracteres")
    private String chavePix;

    /** Dia da compra (horário de Brasília). Vazio = agora. Aceita até 7 dias para trás. */
    private LocalDate dataCompra;

    @NotNull(message = "Forma de pagamento é obrigatória")
    private FormaPagamento formaPagamento;

    @NotNull(message = "Situação do pagamento é obrigatória")
    private StatusPagamento statusPagamento;

    @Size(max = 500, message = "Observação deve ter no máximo 500 caracteres")
    private String observacao;

    @NotEmpty(message = "Adicione pelo menos um material")
    @Size(max = 50, message = "Uma compra pode ter no máximo 50 materiais")
    @Valid
    private List<Item> itens;

    @Data
    public static class Item {
        @NotNull(message = "Material é obrigatório")
        private Long materialId;

        @NotNull(message = "Quantidade é obrigatória")
        @DecimalMin(value = "0.01", message = "Quantidade deve ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "Quantidade deve ter no máximo 2 casas decimais")
        private BigDecimal quantidade;

        @NotNull(message = "Preço é obrigatório")
        @DecimalMin(value = "0.0", message = "Preço não pode ser negativo")
        @Digits(integer = 8, fraction = 2, message = "Preço deve ter no máximo 2 casas decimais")
        private BigDecimal precoUnitario;
    }
}
