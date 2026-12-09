package com.sucatanet.api.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/** Último preço pago por um material, em geral e ao vendedor informado. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UltimoPreco {
    private Long materialId;
    private BigDecimal preco;
    private Instant data;
    private BigDecimal precoVendedor;
    private Instant dataVendedor;
}
