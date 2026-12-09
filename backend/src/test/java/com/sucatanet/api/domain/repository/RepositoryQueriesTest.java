package com.sucatanet.api.domain.repository;

import com.sucatanet.api.domain.model.Coleta;
import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.StatusColeta;
import com.sucatanet.api.domain.model.FormaPagamento;
import com.sucatanet.api.domain.model.StatusPagamento;
import org.springframework.data.domain.PageRequest;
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
    @Autowired
    private CompraRepository compraRepository;
    @Autowired
    private ColetaRepository coletaRepository;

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
    void relatorioDeComprasIgnoraCompraCanceladaETrazOVendedor() {
        Compra valida = em.persist(Compra.builder().vendedorNome("João").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PENDENTE).usuario(usuario).build());
        Compra cancelada = em.persist(Compra.builder().vendedorNome("Maria").formaPagamento(FormaPagamento.DINHEIRO)
                .statusPagamento(StatusPagamento.PAGO).usuario(usuario).cancelada(true).build());
        MovimentacaoEstoque daValida = mov(cobre, TipoMovimentacao.ENTRADA, "10", "12.00");
        daValida.setCompra(valida);
        MovimentacaoEstoque daCancelada = mov(cobre, TipoMovimentacao.ENTRADA, "20", "12.00");
        daCancelada.setCompra(cancelada);
        mov(cobre, TipoMovimentacao.ENTRADA, "5", "12.00"); // entrada antiga, sem compra
        em.flush();
        em.clear();

        List<MovimentacaoEstoque> compras = movimentacaoRepository.findParaRelatorio(TipoMovimentacao.ENTRADA,
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), null);

        assertThat(compras).hasSize(2);
        assertThat(compras).filteredOn(m -> m.getCompra() != null)
                .singleElement().satisfies(m -> assertThat(m.getCompra().getVendedorNome()).isEqualTo("João"));
    }

    @Test
    void buscaDeComprasFiltraPorSituacaoMaterialTextoENumero() {
        Material ferro = em.persist(Material.builder().nome("Ferro").unidadeMedida(UnidadeMedida.KG).build());
        Compra joao = em.persist(Compra.builder().vendedorNome("João Silva").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PENDENTE).valorTotal(new BigDecimal("120.00")).usuario(usuario).build());
        Compra maria = em.persist(Compra.builder().vendedorNome("Maria").formaPagamento(FormaPagamento.DINHEIRO)
                .statusPagamento(StatusPagamento.PAGO).valorTotal(new BigDecimal("30.00")).usuario(usuario).build());
        em.persist(Compra.builder().vendedorNome("Pedro").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PENDENTE).valorTotal(new BigDecimal("99.00"))
                .usuario(usuario).cancelada(true).build());
        mov(cobre, TipoMovimentacao.ENTRADA, "10", "12.00").setCompra(joao);
        mov(ferro, TipoMovimentacao.ENTRADA, "30", "1.00").setCompra(maria);
        em.flush();
        PageRequest p = PageRequest.of(0, 50);

        assertThat(compraRepository.buscar(false, null, null, null, null, null, null, null, p)).hasSize(2);
        assertThat(compraRepository.buscar(true, null, null, null, null, null, null, null, p))
                .extracting(Compra::getVendedorNome).containsExactly("Pedro");
        assertThat(compraRepository.buscar(false, null, null, null, StatusPagamento.PENDENTE, null, null, null, p))
                .extracting(Compra::getVendedorNome).containsExactly("João Silva");
        assertThat(compraRepository.buscar(false, null, null, FormaPagamento.DINHEIRO, null, null, null, null, p))
                .extracting(Compra::getVendedorNome).containsExactly("Maria");
        assertThat(compraRepository.buscar(false, null, null, null, null, ferro.getId(), null, null, p))
                .extracting(Compra::getVendedorNome).containsExactly("Maria");
        assertThat(compraRepository.buscar(false, null, null, null, null, null, "%silva%", null, p))
                .extracting(Compra::getVendedorNome).containsExactly("João Silva");
        assertThat(compraRepository.buscar(false, null, null, null, null, null, "%ferro%", null, p))
                .extracting(Compra::getVendedorNome).containsExactly("Maria");
        assertThat(compraRepository.buscar(false, null, null, null, null, null, "%" + maria.getId() + "%", maria.getId(), p))
                .extracting(Compra::getVendedorNome).contains("Maria");
        assertThat(compraRepository.buscar(false, LocalDateTime.now().plusDays(1), null, null, null, null, null, null, p)).isEmpty();

        Object[] pendentes = compraRepository.resumoPendentes().get(0);
        assertThat(((Number) pendentes[0]).longValue()).isEqualTo(1);
        assertThat(new BigDecimal(pendentes[1].toString())).isEqualByComparingTo("120.00");

        assertThat(movimentacaoRepository.findByCompraIds(List.of(joao.getId(), maria.getId()))).hasSize(2);
    }

    @Test
    void buscaDeColetasPoeAsAFazerPrimeiroEFiltraPorTexto() {
        Coleta feita = em.persist(Coleta.builder().nome("Ana").rua("Rua A").numero("1").bairro("Centro")
                .telefone("11999990000").status(StatusColeta.REALIZADA).realizadaEm(LocalDateTime.now())
                .usuario(usuario).build());
        Coleta antiga = em.persist(Coleta.builder().nome("Bruno").rua("Rua das Flores").numero("10").bairro("Vila Nova")
                .telefone("11988887777").usuario(usuario).build());
        Coleta nova = em.persist(Coleta.builder().nome("Carla").rua("Av. Brasil").numero("200").bairro("Centro")
                .telefone("11977776666").usuario(usuario).build());
        em.flush();
        PageRequest p = PageRequest.of(0, 50);

        assertThat(coletaRepository.buscar(null, null, p)).extracting(Coleta::getNome)
                .containsExactly("Bruno", "Carla", "Ana");
        assertThat(coletaRepository.buscar(StatusColeta.PENDENTE, null, p)).extracting(Coleta::getNome)
                .containsExactly("Bruno", "Carla");
        assertThat(coletaRepository.buscar(StatusColeta.REALIZADA, null, p)).extracting(Coleta::getId)
                .containsExactly(feita.getId());
        assertThat(coletaRepository.buscar(null, "%centro%", p)).extracting(Coleta::getNome)
                .containsExactly("Carla", "Ana");
        assertThat(coletaRepository.buscar(null, "%flores%", p)).extracting(Coleta::getId)
                .containsExactly(antiga.getId());
        assertThat(coletaRepository.buscar(null, "%988887%", p)).extracting(Coleta::getId)
                .containsExactly(antiga.getId());
        assertThat(coletaRepository.countByStatus(StatusColeta.PENDENTE)).isEqualTo(2);
        assertThat(coletaRepository.findDetalhe(nova.getId())).isPresent();
    }

    @Test
    void valorTotalDoEstoqueUsaCustoMedio() {
        em.flush();

        // 150 kg × R$ 11,00 de custo médio (e não × R$ 12,00 do preço de referência)
        assertThat(materialRepository.sumValorTotalEstoque()).isEqualByComparingTo("1650");
    }

    @Test
    void pendentesEUltimosPrecosIgnoramCanceladasEUsamADataDaCompra() {
        Compra antiga = em.persist(Compra.builder().vendedorNome("João").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PENDENTE).usuario(usuario)
                .dataCompra(LocalDateTime.now().minusDays(3)).build());
        Compra nova = em.persist(Compra.builder().vendedorNome("Maria").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PENDENTE).usuario(usuario).build());
        Compra paga = em.persist(Compra.builder().vendedorNome("Maria").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PAGO).usuario(usuario).build());
        Compra cancelada = em.persist(Compra.builder().vendedorNome("João").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PENDENTE).usuario(usuario).cancelada(true).build());
        MovimentacaoEstoque a = mov(cobre, TipoMovimentacao.ENTRADA, "10", "38.00");
        a.setCompra(antiga);
        MovimentacaoEstoque b = mov(cobre, TipoMovimentacao.ENTRADA, "10", "39.50");
        b.setCompra(nova);
        MovimentacaoEstoque c = mov(cobre, TipoMovimentacao.ENTRADA, "10", "99.00");
        c.setCompra(cancelada);
        em.flush();
        em.clear();

        assertThat(compraRepository.findPendentes()).extracting(Compra::getId)
                .containsExactly(antiga.getId(), nova.getId());
        assertThat(compraRepository.findById(paga.getId()).orElseThrow().getDataCompra()).isNotNull();

        List<MovimentacaoEstoque> todos = movimentacaoRepository.findItensDeCompraRecentes(null, PageRequest.of(0, 10));
        assertThat(todos).extracting(MovimentacaoEstoque::getPrecoUnitario)
                .extracting(BigDecimal::toPlainString).containsExactlyInAnyOrder("38.00", "39.50");
        assertThat(movimentacaoRepository.findItensDeCompraRecentes("joão", PageRequest.of(0, 10)))
                .singleElement().satisfies(m -> assertThat(m.getPrecoUnitario()).isEqualByComparingTo("38.00"));
    }

    @Test
    void itemSubstituidoPorCorrecaoSaiDoRelatorioEDoUltimoPreco() {
        Compra compra = em.persist(Compra.builder().vendedorNome("Ana").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PENDENTE).usuario(usuario).build());
        MovimentacaoEstoque antiga = mov(cobre, TipoMovimentacao.ENTRADA, "10", "99.00");
        antiga.setCompra(compra);
        antiga.setSubstituida(true);
        MovimentacaoEstoque nova = mov(cobre, TipoMovimentacao.ENTRADA, "12", "39.00");
        nova.setCompra(compra);
        nova.setCorrecao(true);
        em.flush();
        em.clear();

        assertThat(movimentacaoRepository.findParaRelatorio(TipoMovimentacao.ENTRADA,
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), null))
                .singleElement().satisfies(m -> assertThat(m.getQuantidade()).isEqualByComparingTo("12"));
        assertThat(movimentacaoRepository.findItensDeCompraRecentes(null, PageRequest.of(0, 10)))
                .singleElement().satisfies(m -> assertThat(m.getPrecoUnitario()).isEqualByComparingTo("39.00"));
    }
}
