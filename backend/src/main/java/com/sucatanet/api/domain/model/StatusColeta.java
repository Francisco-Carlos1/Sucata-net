package com.sucatanet.api.domain.model;

/** Situação de uma coleta agendada. */
public enum StatusColeta {
    PENDENTE("A fazer"),
    REALIZADA("Feita");

    private final String descricao;

    StatusColeta(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
