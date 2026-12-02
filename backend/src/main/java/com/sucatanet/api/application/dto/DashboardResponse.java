package com.sucatanet.api.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
public class DashboardResponse {
    private long totalMateriais;
    private long totalAlertas;
    private List<MaterialResponse> materiaisEmAlerta;
    private List<MovimentacaoResponse> ultimasMovimentacoes;
    /** Compras (entradas) de hoje no horário de Brasília: quantas e quanto foi pago. */
    private int comprasHoje;
    private BigDecimal valorComprasHoje;
    private BigDecimal valorTotalEstoque;
}
