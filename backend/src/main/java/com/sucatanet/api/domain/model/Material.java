package com.sucatanet.api.domain.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Table(name = "material")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Material {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(name = "unidade_medida", nullable = false, length = 5)
    private UnidadeMedida unidadeMedida;

    @Column(name = "quantidade_atual", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal quantidadeAtual = BigDecimal.ZERO;

    @Column(name = "estoque_minimo", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal estoqueMinimo = BigDecimal.ZERO;

    @Column(nullable = false)
    @Builder.Default
    private Boolean ativo = true;

    /** Preço de referência: sugerido ao registrar uma compra, pode ser alterado em cada negociação. */
    @Column(nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal preco = BigDecimal.ZERO;

    /** Custo médio ponderado móvel do estoque, recalculado a cada compra (entrada). */
    @Column(name = "custo_medio", nullable = false, precision = 12, scale = 4)
    @Builder.Default
    private BigDecimal custoMedio = BigDecimal.ZERO;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Recalcula o custo médio ponderado para uma compra, considerando o estoque ATUAL
     * (antes de somar a quantidade comprada):
     * novoCusto = (estoque × custoAtual + quantidade × preço) ÷ (estoque + quantidade).
     * Com estoque zerado, o custo médio passa a ser o preço da compra.
     */
    public void aplicarCompra(BigDecimal quantidade, BigDecimal precoUnitario) {
        BigDecimal estoque = quantidadeAtual.max(BigDecimal.ZERO);
        BigDecimal custoAtual = custoMedio != null ? custoMedio : BigDecimal.ZERO;
        BigDecimal novoEstoque = estoque.add(quantidade);

        BigDecimal valorTotal = estoque.multiply(custoAtual).add(quantidade.multiply(precoUnitario));
        this.custoMedio = valorTotal.divide(novoEstoque, 4, RoundingMode.HALF_UP);
    }

    /**
     * Desfaz uma compra no custo médio (cancelamento), considerando o estoque ATUAL
     * (antes de retirar a quantidade): novoCusto = (estoque × custoAtual − quantidade × preço) ÷ (estoque − quantidade).
     * Se o estoque zera, o custo fica como está (a próxima compra adota o próprio preço).
     */
    public void estornarCompra(BigDecimal quantidade, BigDecimal precoUnitario) {
        BigDecimal custoAtual = custoMedio != null ? custoMedio : BigDecimal.ZERO;
        BigDecimal restante = quantidadeAtual.subtract(quantidade);
        if (restante.signum() <= 0) {
            return;
        }
        BigDecimal valorRestante = quantidadeAtual.multiply(custoAtual).subtract(quantidade.multiply(precoUnitario));
        this.custoMedio = valorRestante.max(BigDecimal.ZERO).divide(restante, 4, RoundingMode.HALF_UP);
    }

    /** Valor do estoque a custo médio. */
    public BigDecimal getValorEstoque() {
        BigDecimal custo = custoMedio != null ? custoMedio : BigDecimal.ZERO;
        return quantidadeAtual.multiply(custo).setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isEmAlerta() {
        return estoqueMinimo.compareTo(BigDecimal.ZERO) > 0
                && quantidadeAtual.compareTo(estoqueMinimo) <= 0;
    }
}
