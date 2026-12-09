package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.FormaPagamento;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.StatusPagamento;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompraResponse {
    /** Número da compra. */
    private Long id;
    private String vendedorNome;
    private String chavePix;
    private FormaPagamento formaPagamento;
    private StatusPagamento statusPagamento;
    private BigDecimal valorTotal;
    /** Quantidades separadas por unidade. */
    private BigDecimal totalKg;
    private BigDecimal totalUn;
    private String observacao;
    private Long usuarioId;
    private String usuarioNome;
    /** Momento da compra (pode ser de um dia anterior ao registro). */
    private Instant dataCompra;
    /** Quando foi registrada no sistema. */
    private Instant createdAt;
    private Instant pagoEm;
    private String pagoPorNome;
    /** Se o usuário logado pode cancelar (admin, ou quem registrou, no mesmo dia). */
    private boolean podeCancelar;
    private boolean cancelada;
    private Instant canceladaEm;
    private String canceladaPorNome;
    private Instant corrigidaEm;
    private String corrigidaPorNome;
    private String motivoCancelamento;
    private List<Item> itens;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        /** Movimentação de entrada deste item (usada para corrigir). */
        private Long movimentacaoId;
        private Long materialId;
        private String materialNome;
        private String unidadeMedida;
        private BigDecimal quantidade;
        private BigDecimal precoUnitario;
        private BigDecimal valorTotal;
    }

    /** @param movimentacoes movimentações da compra; só as entradas viram itens. */
    public static CompraResponse from(Compra c, List<MovimentacaoEstoque> movimentacoes) {
        List<Item> itens = movimentacoes.stream()
                .filter(m -> m.getTipo() == TipoMovimentacao.ENTRADA && !Boolean.TRUE.equals(m.getSubstituida()))
                .map(m -> Item.builder()
                        .movimentacaoId(m.getId())
                        .materialId(m.getMaterial().getId())
                        .materialNome(m.getMaterial().getNome())
                        .unidadeMedida(m.getMaterial().getUnidadeMedida().name())
                        .quantidade(m.getQuantidade())
                        .precoUnitario(m.getPrecoUnitario())
                        .valorTotal(valorItem(m.getQuantidade(), m.getPrecoUnitario()))
                        .build())
                .toList();

        BigDecimal kg = BigDecimal.ZERO;
        BigDecimal un = BigDecimal.ZERO;
        for (Item i : itens) {
            if (UnidadeMedida.KG.name().equals(i.getUnidadeMedida())) kg = kg.add(i.getQuantidade());
            else un = un.add(i.getQuantidade());
        }

        return CompraResponse.builder()
                .id(c.getId())
                .vendedorNome(c.getVendedorNome())
                .chavePix(c.getChavePix())
                .formaPagamento(c.getFormaPagamento())
                .statusPagamento(c.getStatusPagamento())
                .valorTotal(c.getValorTotal())
                .totalKg(kg)
                .totalUn(un)
                .observacao(c.getObservacao())
                .usuarioId(c.getUsuario() != null ? c.getUsuario().getId() : null)
                .usuarioNome(c.getUsuario() != null ? c.getUsuario().getNome() : null)
                .dataCompra(FusoHorario.utcParaInstant(c.getDataCompra() != null ? c.getDataCompra() : c.getCreatedAt()))
                .createdAt(FusoHorario.utcParaInstant(c.getCreatedAt()))
                .pagoEm(FusoHorario.utcParaInstant(c.getPagoEm()))
                .pagoPorNome(c.getPagoPor() != null ? c.getPagoPor().getNome() : null)
                .cancelada(Boolean.TRUE.equals(c.getCancelada()))
                .canceladaEm(FusoHorario.utcParaInstant(c.getCanceladaEm()))
                .canceladaPorNome(c.getCanceladaPor() != null ? c.getCanceladaPor().getNome() : null)
                .corrigidaEm(FusoHorario.utcParaInstant(c.getCorrigidaEm()))
                .corrigidaPorNome(c.getCorrigidaPor() != null ? c.getCorrigidaPor().getNome() : null)
                .motivoCancelamento(c.getMotivoCancelamento())
                .itens(itens)
                .build();
    }

    public static BigDecimal valorItem(BigDecimal quantidade, BigDecimal preco) {
        BigDecimal p = preco != null ? preco : BigDecimal.ZERO;
        return quantidade.multiply(p).setScale(2, RoundingMode.HALF_UP);
    }
}
