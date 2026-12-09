package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.TipoMovimentacao;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Relatório de compras (ENTRADA) ou saídas (SAIDA) de um período, com resumo por material e lista detalhada. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelatorioMovimentacoesResponse {

    private TipoMovimentacao tipo;
    /** Primeiro e último dia do período (inclusive), no horário de Brasília. */
    private LocalDate inicio;
    private LocalDate fim;
    private Long materialId;
    private String materialNome;

    private Integer totalMovimentacoes;
    private Integer totalMateriais;
    /** Quantidades separadas por unidade: somar kg com unidades não faz sentido. */
    private BigDecimal totalKg;
    private BigDecimal totalUn;
    /** Total pago nas compras; nulo em saídas. */
    private BigDecimal valorTotal;

    private List<ResumoMaterial> resumo;
    private List<Item> itens;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResumoMaterial {
        private Long materialId;
        private String materialNome;
        private String unidadeMedida;
        private BigDecimal quantidade;
        private Integer movimentacoes;
        /** Compras: total pago e preço médio pago no período. Nulos em saídas. */
        private BigDecimal valorTotal;
        private BigDecimal precoMedio;
        private BigDecimal custoMedioAtual;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        private Long id;
        private Instant dataHora;
        private Long materialId;
        private String materialNome;
        private String unidadeMedida;
        private BigDecimal quantidade;
        private BigDecimal precoUnitario;
        private BigDecimal valorTotal;
        private String usuarioNome;
        private String observacao;
        /** Só em compras registradas pela tela Compras. */
        private Long compraId;
        private String vendedorNome;
        /** "Pago" ou "Não pago". */
        private String situacaoPagamento;
    }
}
