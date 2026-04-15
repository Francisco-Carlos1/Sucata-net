package com.sucatanet.api.domain.model;

public enum TipoMovimentacao {
    ENTRADA,
    SAIDA,
    AJUSTE_POSITIVO,
    AJUSTE_NEGATIVO;

    public boolean reduzEstoque() {
        return this == SAIDA || this == AJUSTE_NEGATIVO;
    }

    public boolean aumentaEstoque() {
        return this == ENTRADA || this == AJUSTE_POSITIVO;
    }
}
