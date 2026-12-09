package com.sucatanet.api.domain.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Compra de material de um vendedor. Cada material comprado é uma movimentação de ENTRADA
 * ligada a esta compra (é ela que soma ao estoque e recalcula o custo médio).
 * Compras não são apagadas: cancelar devolve o estoque com movimentações de AJUSTE_NEGATIVO.
 */
@Entity
@Table(name = "compra")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Compra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Nome de quem vendeu o material (opcional). */
    @Column(name = "vendedor_nome", length = 120)
    private String vendedorNome;

    @Column(name = "chave_pix", length = 140)
    private String chavePix;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pagamento", nullable = false, length = 20)
    private FormaPagamento formaPagamento;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_pagamento", nullable = false, length = 20)
    private StatusPagamento statusPagamento;

    /** Soma dos itens, cada um arredondado a 2 casas. */
    @Column(name = "valor_total", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal valorTotal = BigDecimal.ZERO;

    @Column(length = 500)
    private String observacao;

    /** Quem registrou a compra. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    /**
     * Momento da compra (UTC): normalmente o do registro; numa compra lançada depois, o dia escolhido.
     * Relatórios, Início e lista usam esta data. {@link #createdAt} guarda quando foi registrada.
     */
    @Column(name = "data_compra", nullable = false)
    private LocalDateTime dataCompra;

    @Column(name = "pago_em")
    private LocalDateTime pagoEm;

    /** Quem marcou como paga. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pago_por_id")
    private Usuario pagoPor;

    /** Última correção de item (quem e quando). */
    @Column(name = "corrigida_em")
    private LocalDateTime corrigidaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "corrigida_por_id")
    private Usuario corrigidaPor;

    @Column(nullable = false)
    @Builder.Default
    private Boolean cancelada = false;

    @Column(name = "cancelada_em")
    private LocalDateTime canceladaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelada_por_id")
    private Usuario canceladaPor;

    @Column(name = "motivo_cancelamento", length = 255)
    private String motivoCancelamento;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void preencherDataCompra() {
        if (dataCompra == null) {
            dataCompra = LocalDateTime.now(java.time.ZoneOffset.UTC);
        }
    }
}
