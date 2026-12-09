package com.sucatanet.api.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "movimentacao_estoque")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimentacaoEstoque {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "material_id", nullable = false)
    private Material material;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMovimentacao tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantidade;

    @Column(name = "quantidade_anterior", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantidadeAnterior;

    @Column(name = "quantidade_posterior", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantidadePosterior;

    /** Preço unitário negociado; preenchido apenas em compras (ENTRADA). */
    @Column(name = "preco_unitario", precision = 10, scale = 2)
    private BigDecimal precoUnitario;

    @Column(length = 500)
    private String observacao;

    /** Compra que originou esta entrada (ou o seu cancelamento). Nulo nas demais movimentações. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "compra_id")
    private Compra compra;

    /** Item de compra que foi corrigido: sai do comprovante e dos relatórios (fica só no histórico). */
    @Column(nullable = false)
    @Builder.Default
    private Boolean substituida = false;

    /** Gerada pela correção de um item de compra (a entrada nova ou o ajuste que retira a antiga). */
    @Column(nullable = false)
    @Builder.Default
    private Boolean correcao = false;

    /**
     * Momento da movimentação (UTC). Preenchido com a hora atual ao gravar; nas entradas de uma
     * compra lançada depois, recebe a data da compra para relatórios e Início ficarem no dia certo.
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void preencherMomento() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now(java.time.ZoneOffset.UTC);
        }
    }
}
