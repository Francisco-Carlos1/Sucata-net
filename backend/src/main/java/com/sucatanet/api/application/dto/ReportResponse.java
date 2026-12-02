package com.sucatanet.api.application.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportResponse {
    private String periodo;
    private LocalDateTime dataInicio;
    private LocalDateTime dataFim;
    private BigDecimal totalQuantidade;
    private Integer totalMateriais;
    private Integer totalMovimentacoes;
    /** Total efetivamente pago nas compras do período (preço negociado de cada compra). */
    private BigDecimal valorTotal;
    private List<MaterialReportItem> itens;
}
