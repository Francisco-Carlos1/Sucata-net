package com.sucatanet.api.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaterialReportItem {
    private Long materialId;
    private String materialNome;
    private String unidadeMedida;
    private BigDecimal quantidade;
    private Integer totalEntradas;
    /** Preço médio efetivamente pago no período: valorTotal ÷ quantidade. */
    private BigDecimal precoMedioCompra;
    /** Soma de quantidade × preço negociado de cada compra do período. */
    private BigDecimal valorTotal;
    /** Custo médio atual do estoque do material. */
    private BigDecimal custoMedioAtual;
}
