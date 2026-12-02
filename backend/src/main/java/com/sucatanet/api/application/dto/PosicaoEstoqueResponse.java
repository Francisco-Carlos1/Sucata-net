package com.sucatanet.api.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Fotografia do estoque no momento: quantidade, custo médio e valor de cada material ativo. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PosicaoEstoqueResponse {

    private Instant geradoEm;
    private Integer totalMateriais;
    private Integer totalEmAlerta;
    private BigDecimal valorTotal;
    private List<Item> itens;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        private Long materialId;
        private String materialNome;
        private String unidadeMedida;
        private BigDecimal quantidade;
        private BigDecimal estoqueMinimo;
        private BigDecimal custoMedio;
        private BigDecimal valorEstoque;
        private boolean emAlerta;
    }
}
