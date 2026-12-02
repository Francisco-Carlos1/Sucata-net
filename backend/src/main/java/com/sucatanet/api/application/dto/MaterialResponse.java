package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.UnidadeMedida;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
public class MaterialResponse {
    private Long id;
    private String nome;
    private UnidadeMedida unidadeMedida;
    private BigDecimal quantidadeAtual;
    private BigDecimal estoqueMinimo;
    private BigDecimal preco;
    private BigDecimal custoMedio;
    private BigDecimal valorEstoque;
    private boolean emAlerta;
    private boolean ativo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static MaterialResponse fromEntity(Material material) {
        return MaterialResponse.builder()
                .id(material.getId())
                .nome(material.getNome())
                .unidadeMedida(material.getUnidadeMedida())
                .quantidadeAtual(material.getQuantidadeAtual())
                .estoqueMinimo(material.getEstoqueMinimo())
                .preco(material.getPreco())
                .custoMedio(material.getCustoMedio() == null ? null
                        : material.getCustoMedio().setScale(2, java.math.RoundingMode.HALF_UP))
                .valorEstoque(material.getValorEstoque())
                .emAlerta(material.isEmAlerta())
                .ativo(material.getAtivo())
                .createdAt(material.getCreatedAt())
                .updatedAt(material.getUpdatedAt())
                .build();
    }
}
