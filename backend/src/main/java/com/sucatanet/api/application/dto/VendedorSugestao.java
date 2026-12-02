package com.sucatanet.api.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/** Vendedor já usado em compras anteriores, com a última chave Pix informada. */
@Data
@AllArgsConstructor
public class VendedorSugestao {
    private String nome;
    private String chavePix;
}
