package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.CompraRequest;
import com.sucatanet.api.application.dto.CompraResponse;
import com.sucatanet.api.application.dto.VendedorSugestao;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.EstoqueInsuficienteException;
import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.FormaPagamento;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.StatusPagamento;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.CompraRepository;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CompraServiceTest {

    @Mock private CompraRepository compraRepository;
    @Mock private MovimentacaoEstoqueRepository movimentacaoRepository;
    @Mock private MaterialRepository materialRepository;
    @Mock private AuthService authService;

    private CompraService service;
    private Usuario operador;
    private Material cobre;
    private Material ferro;
    /** Tudo que foi gravado em movimentacao_estoque durante o teste. */
    private final List<MovimentacaoEstoque> gravadas = new ArrayList<>();

    @BeforeEach
    void setUp() {
        FusoHorario fuso = new FusoHorario(ZoneId.of("America/Sao_Paulo"),
                Clock.fixed(Instant.parse("2026-12-02T15:00:00Z"), ZoneOffset.UTC));
        MovimentacaoService movimentacaoService = new MovimentacaoService(movimentacaoRepository, materialRepository, authService);
        service = new CompraService(compraRepository, movimentacaoRepository, movimentacaoService, authService, fuso);

        operador = Usuario.builder().id(7L).nome("Operador").login("operador").role(Role.OPERADOR).build();
        cobre = Material.builder().id(1L).nome("Cobre mel").unidadeMedida(UnidadeMedida.KG)
                .quantidadeAtual(new BigDecimal("100.00")).custoMedio(new BigDecimal("10.00"))
                .preco(new BigDecimal("10.00")).build();
        ferro = Material.builder().id(2L).nome("Ferro").unidadeMedida(UnidadeMedida.KG)
                .quantidadeAtual(BigDecimal.ZERO).custoMedio(BigDecimal.ZERO).build();

        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(materialRepository.findByIdComLock(1L)).thenReturn(Optional.of(cobre));
        when(materialRepository.findByIdComLock(2L)).thenReturn(Optional.of(ferro));
        when(compraRepository.save(any(Compra.class))).thenAnswer(inv -> {
            Compra c = inv.getArgument(0);
            if (c.getId() == null) c.setId(5L);
            return c;
        });
        when(movimentacaoRepository.save(any(MovimentacaoEstoque.class))).thenAnswer(inv -> {
            MovimentacaoEstoque m = inv.getArgument(0);
            gravadas.add(m);
            return m;
        });
    }

    private static CompraRequest.Item item(long materialId, String qtd, String preco) {
        CompraRequest.Item i = new CompraRequest.Item();
        i.setMaterialId(materialId);
        i.setQuantidade(new BigDecimal(qtd));
        i.setPrecoUnitario(new BigDecimal(preco));
        return i;
    }

    private static CompraRequest compra(StatusPagamento status, CompraRequest.Item... itens) {
        CompraRequest r = new CompraRequest();
        r.setVendedorNome("  João  ");
        r.setChavePix("joao@exemplo.com");
        r.setFormaPagamento(FormaPagamento.PIX);
        r.setStatusPagamento(status);
        r.setItens(List.of(itens));
        return r;
    }

    // ─── Registrar ─────────────────────────────────────────────

    @Test
    void compraComVariosMateriaisSomaAoEstoqueERecalculaOCustoMedio() {
        // 100 kg a R$ 10,00 em estoque + 50 kg a R$ 13,00 = R$ 11,00/kg
        CompraResponse resp = service.registrar(compra(StatusPagamento.PENDENTE,
                item(1, "50", "13.00"), item(2, "200.5", "0.85")));

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("150");
        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("11.00");
        assertThat(ferro.getQuantidadeAtual()).isEqualByComparingTo("200.5");
        assertThat(ferro.getCustoMedio()).isEqualByComparingTo("0.85");

        // 650,00 + 170,43 (200,5 × 0,85 = 170,425 → 170,43)
        assertThat(resp.getValorTotal()).isEqualByComparingTo("820.43");
        assertThat(resp.getTotalKg()).isEqualByComparingTo("250.5");
        assertThat(resp.getItens()).hasSize(2);
        assertThat(resp.getItens().get(1).getValorTotal()).isEqualByComparingTo("170.43");
        assertThat(resp.getVendedorNome()).isEqualTo("João");
        assertThat(resp.getStatusPagamento()).isEqualTo(StatusPagamento.PENDENTE);
        assertThat(resp.getPagoEm()).isNull();

        assertThat(gravadas).hasSize(2).allMatch(m -> m.getTipo() == TipoMovimentacao.ENTRADA);
        assertThat(gravadas.get(0).getObservacao()).isEqualTo("Compra nº 5 · João");
        assertThat(gravadas.get(0).getCompra().getId()).isEqualTo(5L);
        assertThat(gravadas.get(0).getPrecoUnitario()).isEqualByComparingTo("13.00");
    }

    @Test
    void compraPagaGuardaQuandoFoiPaga() {
        CompraResponse resp = service.registrar(compra(StatusPagamento.PAGO, item(1, "10", "12.00")));

        assertThat(resp.getStatusPagamento()).isEqualTo(StatusPagamento.PAGO);
        assertThat(resp.getPagoEm()).isNotNull();
    }

    @Test
    void mesmoMaterialDuasVezesNaMesmaCompraSomaAsDuasEntradas() {
        service.registrar(compra(StatusPagamento.PENDENTE, item(1, "50", "13.00"), item(1, "50", "16.00")));

        // (100×10 + 50×13 + 50×16) ÷ 200 = 12,25
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("200");
        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("12.25");
    }

    @Test
    void materialDesativadoRecusaACompra() {
        ferro.setAtivo(false);

        assertThatThrownBy(() -> service.registrar(compra(StatusPagamento.PENDENTE, item(2, "10", "1.00"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Ferro");
    }

    // ─── Cancelar ──────────────────────────────────────────────

    /** Compra nº 5 de 50 kg de cobre a R$ 13,00, já somada ao estoque (150 kg a R$ 11,00). */
    private Compra compraRegistrada() {
        Compra c = Compra.builder().id(5L).vendedorNome("João").formaPagamento(FormaPagamento.PIX)
                .statusPagamento(StatusPagamento.PENDENTE).valorTotal(new BigDecimal("650.00"))
                .usuario(operador).cancelada(false).createdAt(LocalDateTime.of(2026, 12, 2, 14, 0)).build();
        MovimentacaoEstoque entrada = MovimentacaoEstoque.builder().id(30L).compra(c).material(cobre)
                .usuario(operador).tipo(TipoMovimentacao.ENTRADA).quantidade(new BigDecimal("50"))
                .precoUnitario(new BigDecimal("13.00")).build();
        cobre.setQuantidadeAtual(new BigDecimal("150"));
        cobre.setCustoMedio(new BigDecimal("11.00"));

        when(compraRepository.findByIdComLock(5L)).thenReturn(Optional.of(c));
        when(compraRepository.findDetalhe(5L)).thenReturn(Optional.of(c));
        when(movimentacaoRepository.findByCompraIdOrderByIdAsc(5L)).thenReturn(List.of(entrada));
        when(movimentacaoRepository.findByCompraIds(anyList())).thenReturn(List.of(entrada));
        return c;
    }

    @Test
    void cancelarDevolveOEstoqueEDesfazOCustoMedio() {
        Compra c = compraRegistrada();

        CompraResponse resp = service.cancelar(5L, " vendedor desistiu ");

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("100");
        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("10.00");
        assertThat(gravadas).hasSize(1);
        MovimentacaoEstoque estorno = gravadas.get(0);
        assertThat(estorno.getTipo()).isEqualTo(TipoMovimentacao.AJUSTE_NEGATIVO);
        assertThat(estorno.getCompra()).isSameAs(c);
        assertThat(estorno.getObservacao()).isEqualTo("Cancelamento da compra nº 5");

        assertThat(c.getCancelada()).isTrue();
        assertThat(c.getCanceladaPor()).isSameAs(operador);
        assertThat(c.getMotivoCancelamento()).isEqualTo("vendedor desistiu");
        assertThat(resp.isCancelada()).isTrue();
    }

    @Test
    void naoCancelaSeOMaterialJaSaiuDoEstoque() {
        Compra c = compraRegistrada();
        cobre.setQuantidadeAtual(new BigDecimal("30"));

        assertThatThrownBy(() -> service.cancelar(5L, null))
                .isInstanceOf(EstoqueInsuficienteException.class)
                .hasMessageContaining("só restam 30 kg");

        assertThat(c.getCancelada()).isFalse();
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("30");
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void naoCancelaDuasVezes() {
        Compra c = compraRegistrada();
        c.setCancelada(true);

        assertThatThrownBy(() -> service.cancelar(5L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("já foi cancelada");
    }

    // ─── Pagamento ─────────────────────────────────────────────

    @Test
    void marcarComoPagoGuardaADataEVoltarParaNaoPagoLimpa() {
        Compra c = compraRegistrada();

        service.alterarPagamento(5L, StatusPagamento.PAGO);
        assertThat(c.getStatusPagamento()).isEqualTo(StatusPagamento.PAGO);
        assertThat(c.getPagoEm()).isNotNull();

        service.alterarPagamento(5L, StatusPagamento.PENDENTE);
        assertThat(c.getPagoEm()).isNull();
    }

    @Test
    void compraCanceladaNaoMudaOPagamento() {
        Compra c = compraRegistrada();
        c.setCancelada(true);

        assertThatThrownBy(() -> service.alterarPagamento(5L, StatusPagamento.PAGO))
                .isInstanceOf(BusinessException.class);
        assertThat(c.getStatusPagamento()).isEqualTo(StatusPagamento.PENDENTE);
    }

    // ─── Busca e sugestões ─────────────────────────────────────

    @Test
    void buscaPorNumeroDaCompraAceitaNumeroComOuSemNº() {
        when(compraRepository.buscar(anyBoolean(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());

        service.listar("nº 12", null, null, null, null, null, false);
        service.listar("joão", null, null, null, null, null, false);

        ArgumentCaptor<Long> numero = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> termo = ArgumentCaptor.forClass(String.class);
        verify(compraRepository, org.mockito.Mockito.times(2)).buscar(eq(false), isNull(), isNull(), isNull(),
                isNull(), isNull(), termo.capture(), numero.capture(), any());
        assertThat(numero.getAllValues()).containsExactly(12L, null);
        assertThat(termo.getAllValues()).containsExactly("%nº 12%", "%joão%");
    }

    @Test
    void periodoInvertidoEhRecusado() {
        assertThatThrownBy(() -> service.listar(null, java.time.LocalDate.of(2026, 12, 2),
                java.time.LocalDate.of(2026, 12, 1), null, null, null, false))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void sugestoesDeVendedorNaoRepetemNomeEGuardamAUltimaChavePix() {
        when(compraRepository.findRecentesComVendedor(any())).thenReturn(List.of(
                Compra.builder().vendedorNome("João").chavePix(null).build(),
                Compra.builder().vendedorNome("Maria").chavePix("maria-pix").build(),
                Compra.builder().vendedorNome("joão ").chavePix("joao-pix").build()));

        List<VendedorSugestao> sugestoes = service.vendedores();

        assertThat(sugestoes).extracting(VendedorSugestao::getNome).containsExactly("João", "Maria");
        assertThat(sugestoes.get(0).getChavePix()).isEqualTo("joao-pix");
    }
}
