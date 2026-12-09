package com.sucatanet.api.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

/** Quanto falta pagar aos vendedores (compras não pagas e não canceladas). */
@Data
@AllArgsConstructor
public class ComprasPendentesResponse {
    private long quantidade;
    private BigDecimal valor;
}
