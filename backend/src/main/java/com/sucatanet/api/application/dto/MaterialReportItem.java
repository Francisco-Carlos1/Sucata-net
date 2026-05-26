package com.sucatanet.api.application.dto;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    private BigDecimal precoUnitarioAtual;
    private BigDecimal valorEstimado;
}
