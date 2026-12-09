package com.sucatanet.api.domain.model;

public enum FormaPagamento {
    PIX("Pix"),
    DINHEIRO("Dinheiro"),
    TRANSFERENCIA("Transferência"),
    OUTROS("Outros");

    private final String descricao;

    FormaPagamento(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
