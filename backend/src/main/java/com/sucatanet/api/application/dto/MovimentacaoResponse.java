package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
public class MovimentacaoResponse {
    private Long id;
    private Long materialId;
    private String materialNome;
    private String materialUnidade;
    private Long usuarioId;
    private String usuarioNome;
    private TipoMovimentacao tipo;
    private BigDecimal quantidade;
    private BigDecimal quantidadeAnterior;
    private BigDecimal quantidadePosterior;
    private BigDecimal precoUnitario;
    private BigDecimal valorTotal;
    private String observacao;
    /** Compra que originou a movimentação, se houver. */
    private Long compraId;
    /** Entrada de compra que foi corrigida depois (vale a entrada nova). */
    private boolean substituida;
    /** Movimentação gerada pela correção de um item de compra. */
    private boolean correcao;
    private Instant createdAt;

    public static MovimentacaoResponse fromEntity(MovimentacaoEstoque mov) {
        return MovimentacaoResponse.builder()
                .id(mov.getId())
                .materialId(mov.getMaterial().getId())
                .materialNome(mov.getMaterial().getNome())
                .materialUnidade(mov.getMaterial().getUnidadeMedida().getDescricao())
                .usuarioId(mov.getUsuario().getId())
                .usuarioNome(mov.getUsuario().getNome())
                .tipo(mov.getTipo())
                .quantidade(mov.getQuantidade())
                .quantidadeAnterior(mov.getQuantidadeAnterior())
                .quantidadePosterior(mov.getQuantidadePosterior())
                .precoUnitario(mov.getPrecoUnitario())
                .valorTotal(mov.getPrecoUnitario() == null ? null
                        : mov.getQuantidade().multiply(mov.getPrecoUnitario()).setScale(2, java.math.RoundingMode.HALF_UP))
                .observacao(mov.getObservacao())
                .compraId(mov.getCompra() != null ? mov.getCompra().getId() : null)
                .substituida(Boolean.TRUE.equals(mov.getSubstituida()))
                .correcao(Boolean.TRUE.equals(mov.getCorrecao()))
                .createdAt(FusoHorario.utcParaInstant(mov.getCreatedAt()))
                .build();
    }
}
