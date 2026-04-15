package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
    private String observacao;
    private LocalDateTime createdAt;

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
                .observacao(mov.getObservacao())
                .createdAt(mov.getCreatedAt())
                .build();
    }
}
