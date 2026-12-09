package com.sucatanet.api.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Compras não pagas de um vendedor, para pagar todas de uma vez. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PendenciaVendedor {
    /** Nome como foi digitado na compra mais recente; nulo = compras sem vendedor. */
    private String vendedorNome;
    private String chavePix;
    private long quantidade;
    private BigDecimal valor;
    /** Compra não paga mais antiga. */
    private Instant desde;
    private List<Long> compraIds;
}
