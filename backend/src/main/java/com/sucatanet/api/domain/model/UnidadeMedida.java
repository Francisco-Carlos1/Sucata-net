package com.sucatanet.api.domain.model;

public enum UnidadeMedida {
    KG("kg"),
    UN("un");

    private final String descricao;

    UnidadeMedida(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
