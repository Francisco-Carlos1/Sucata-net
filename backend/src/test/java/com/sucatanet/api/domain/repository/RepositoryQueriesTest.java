package com.sucatanet.api.domain.repository;

import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Executa as consultas JPQL de verdade (H2 em modo MySQL), garantindo que compilam
 * e calculam certo. Flyway fica desligado: o esquema vem das entidades.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:sucatanet;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class RepositoryQueriesTest {

    @Autowired
    private TestEntityManager em;
    @Autowired
    private MovimentacaoEstoqueRepository movimentacaoRepository;
    @Autowired
    private MaterialRepository materialRepository;

    private Usuario usuario;
    private Material cobre;

    @BeforeEach
    void setUp() {
        usuario = em.persist(Usuario.builder().nome("Op").login("op").senha("x").role(Role.OPERADOR).build());
        cobre = em.persist(Material.builder().nome("Cobre").unidadeMedida(UnidadeMedida.KG)
                .quantidadeAtual(new BigDecimal("150")).custoMedio(new BigDecimal("11.0000"))
                .preco(new BigDecimal("12.00")).build());
    }

    private MovimentacaoEstoque mov(Material material, TipoMovimentacao tipo, String qtd, String preco) {
        return em.persist(MovimentacaoEstoque.builder()
                .material(material).usuario(usuario).tipo(tipo)
                .quantidade(new BigDecimal(qtd))
                .quantidadeAnterior(BigDecimal.ZERO).quantidadePosterior(BigDecimal.ZERO)
                .precoUnitario(preco == null ? null : new BigDecimal(preco))
                .build());
    }

    @Test
    void relatorioFiltraPorTipoPeriodoEMaterial() {
        Material latas = em.persist(Material.builder().nome("Latas").unidadeMedida(UnidadeMedida.UN).build());
        mov(cobre, TipoMovimentacao.ENTRADA, "100", "10.00");
        mov(cobre, TipoMovimentacao.ENTRADA, "50", "13.00");
        mov(latas, TipoMovimentacao.ENTRADA, "40", "0.35");
        mov(cobre, TipoMovimentacao.SAIDA, "30", null);
        em.flush();
        LocalDateTime inicio = LocalDateTime.now().minusDays(1);
        LocalDateTime fim = LocalDateTime.now().plusDays(1);

        List<MovimentacaoEstoque> compras = movimentacaoRepository.findParaRelatorio(TipoMovimentacao.ENTRADA, inicio, fim, null);
        List<MovimentacaoEstoque> comprasCobre = movimentacaoRepository.findParaRelatorio(TipoMovimentacao.ENTRADA, inicio, fim, cobre.getId());
        List<MovimentacaoEstoque> saidas = movimentacaoRepository.findParaRelatorio(TipoMovimentacao.SAIDA, inicio, fim, null);
        List<MovimentacaoEstoque> amanha = movimentacaoRepository.findParaRelatorio(TipoMovimentacao.ENTRADA, fim, fim.plusDays(1), null);

        assertThat(compras).hasSize(3);
        assertThat(comprasCobre).hasSize(2).allMatch(m -> m.getMaterial().getNome().equals("Cobre"));
        assertThat(saidas).hasSize(1);
        assertThat(amanha).isEmpty();
        // material e usuário vêm carregados (JOIN FETCH) para montar o relatório fora da consulta
        assertThat(compras.get(0).getUsuario().getNome()).isEqualTo("Op");
    }

    @Test
    void valorTotalDoEstoqueUsaCustoMedio() {
        em.flush();

        // 150 kg × R$ 11,00 de custo médio (e não × R$ 12,00 do preço de referência)
        assertThat(materialRepository.sumValorTotalEstoque()).isEqualByComparingTo("1650");
    }
}
