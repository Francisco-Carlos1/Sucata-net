package com.sucatanet.api.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Regra do custo médio ponderado móvel aplicada a uma sequência realista de compras e vendas. */
class MaterialCustoMedioTest {

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    /** Simula o que o serviço faz: recalcula o custo antes de somar a quantidade comprada. */
    private static void comprar(Material m, String qtd, String preco) {
        m.aplicarCompra(bd(qtd), bd(preco));
        m.setQuantidadeAtual(m.getQuantidadeAtual().add(bd(qtd)));
    }

    private static void vender(Material m, String qtd) {
        m.setQuantidadeAtual(m.getQuantidadeAtual().subtract(bd(qtd)));
    }

    @Test
    void sequenciaDeComprasEVendas() {
        Material aluminio = Material.builder().nome("Alumínio").unidadeMedida(UnidadeMedida.KG).build();

        comprar(aluminio, "100", "8.00");     // 100 kg, custo 8,00
        assertThat(aluminio.getCustoMedio()).isEqualByComparingTo("8.00");

        comprar(aluminio, "300", "9.00");     // (800 + 2700) / 400 = 8,75
        assertThat(aluminio.getCustoMedio()).isEqualByComparingTo("8.75");

        vender(aluminio, "200");              // venda não muda o custo
        assertThat(aluminio.getCustoMedio()).isEqualByComparingTo("8.75");
        assertThat(aluminio.getValorEstoque()).isEqualByComparingTo("1750.00");

        comprar(aluminio, "100", "10.00");    // (200×8,75 + 100×10) / 300 = 9,1667
        assertThat(aluminio.getCustoMedio()).isEqualByComparingTo("9.1667");
        assertThat(aluminio.getValorEstoque()).isEqualByComparingTo("2750.01");
    }

    @Test
    void compraGratuitaReduzOCustoMedio() {
        Material ferro = Material.builder().nome("Ferro").unidadeMedida(UnidadeMedida.KG)
                .quantidadeAtual(bd("100")).custoMedio(bd("1.00")).build();

        comprar(ferro, "100", "0");

        assertThat(ferro.getCustoMedio()).isEqualByComparingTo("0.50");
    }
}
