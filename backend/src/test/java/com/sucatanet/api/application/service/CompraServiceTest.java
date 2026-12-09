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
import java.time.LocalDate;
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
        assertThat(resp.getPagoPorNome()).isEqualTo("Operador");
    }

    // ─── Data da compra ────────────────────────────────────────

    @Test
    void semDataACompraFicaComAHoraAtual() {
        // Relógio do teste: 02/12/2026 15:00 UTC
        CompraResponse resp = service.registrar(compra(StatusPagamento.PENDENTE, item(1, "10", "12.00")));

        assertThat(resp.getDataCompra()).isEqualTo(Instant.parse("2026-12-02T15:00:00Z"));
        assertThat(gravadas.get(0).getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 15, 0));
    }

    @Test
    void compraDeDiaAnteriorEntraNoDiaEscolhido() {
        CompraRequest r = compra(StatusPagamento.PENDENTE, item(1, "10", "12.00"));
        r.setDataCompra(LocalDate.of(2026, 11, 30));

        CompraResponse resp = service.registrar(r);

        // Meio-dia de 30/11 em Brasília = 15:00 UTC; a entrada no estoque fica no mesmo dia
        assertThat(resp.getDataCompra()).isEqualTo(Instant.parse("2026-11-30T15:00:00Z"));
        assertThat(gravadas.get(0).getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 11, 30, 15, 0));
    }

    @Test
    void dataNoFuturoOuMuitoAntigaEhRecusada() {
        CompraRequest futura = compra(StatusPagamento.PENDENTE, item(1, "10", "12.00"));
        futura.setDataCompra(LocalDate.of(2026, 12, 3));
        assertThatThrownBy(() -> service.registrar(futura))
                .isInstanceOf(BusinessException.class).hasMessageContaining("depois de hoje");

        CompraRequest antiga = compra(StatusPagamento.PENDENTE, item(1, "10", "12.00"));
        antiga.setDataCompra(LocalDate.of(2026, 11, 24));
        assertThatThrownBy(() -> service.registrar(antiga))
                .isInstanceOf(BusinessException.class).hasMessageContaining("7 dias");
        assertThat(gravadas).isEmpty();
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
    void operadorNaoCancelaCompraDeOutroUsuario() {
        Compra c = compraRegistrada();
        c.setUsuario(Usuario.builder().id(99L).nome("Outro").role(Role.OPERADOR).build());

        assertThat(service.buscarPorId(5L).isPodeCancelar()).isFalse();
        assertThatThrownBy(() -> service.cancelar(5L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("administrador");
        assertThat(c.getCancelada()).isFalse();
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("150");
    }

    @Test
    void operadorNaoCancelaCompraDeOutroDia() {
        Compra c = compraRegistrada();
        // 01/12 às 20:00 em Brasília (23:00 UTC); hoje é 02/12
        c.setCreatedAt(LocalDateTime.of(2026, 12, 1, 23, 0));

        assertThatThrownBy(() -> service.cancelar(5L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("mesmo dia");
    }

    @Test
    void administradorCancelaQualquerCompra() {
        Compra c = compraRegistrada();
        c.setCreatedAt(LocalDateTime.of(2026, 11, 20, 12, 0));
        Usuario admin = Usuario.builder().id(1L).nome("Admin").login("admin").role(Role.ADMIN).build();
        when(authService.getAuthenticatedUsuario()).thenReturn(admin);

        service.cancelar(5L, null);

        assertThat(c.getCancelada()).isTrue();
        assertThat(c.getCanceladaPor()).isSameAs(admin);
    }

    // ─── Corrigir item ─────────────────────────────────────────

    private static com.sucatanet.api.application.dto.CorrecaoItemRequest correcao(String qtd, String preco, String motivo) {
        var r = new com.sucatanet.api.application.dto.CorrecaoItemRequest();
        r.setQuantidade(new BigDecimal(qtd));
        r.setPrecoUnitario(new BigDecimal(preco));
        r.setMotivo(motivo);
        return r;
    }

    @Test
    void corrigirPesoParaMaisSomaSoADiferencaEAjustaOCusto() {
        Compra c = compraRegistrada();

        service.corrigirItem(5L, 30L, correcao("60", "13.00", " balança errada "));

        // Como se a compra tivesse sido de 60 kg: (100 × 10 + 60 × 13) ÷ 160 = 11,125
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("160");
        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("11.125");
        assertThat(gravadas).hasSize(3); // entrada nova, ajuste que retira a antiga e a antiga marcada
        MovimentacaoEstoque nova = gravadas.get(0);
        assertThat(nova.getTipo()).isEqualTo(TipoMovimentacao.ENTRADA);
        assertThat(nova.getQuantidade()).isEqualByComparingTo("60");
        assertThat(nova.getCorrecao()).isTrue();
        MovimentacaoEstoque ajuste = gravadas.get(1);
        assertThat(ajuste.getTipo()).isEqualTo(TipoMovimentacao.AJUSTE_NEGATIVO);
        assertThat(ajuste.getQuantidade()).isEqualByComparingTo("50");
        assertThat(ajuste.getObservacao()).isEqualTo("Correção da compra nº 5: Cobre mel peso 50 → 60 kg. Motivo: balança errada");
        assertThat(gravadas.get(2).getId()).isEqualTo(30L);
        assertThat(gravadas.get(2).getSubstituida()).isTrue();

        assertThat(c.getValorTotal()).isEqualByComparingTo("780.00");
        assertThat(c.getCorrigidaPor()).isSameAs(operador);
        assertThat(c.getCorrigidaEm()).isNotNull();
    }

    @Test
    void corrigirSoOPrecoNaoMudaOEstoque() {
        Compra c = compraRegistrada();

        service.corrigirItem(5L, 30L, correcao("50", "15.00", null));

        // (100 × 10 + 50 × 15) ÷ 150 = 11,6667
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("150");
        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("11.6667");
        assertThat(c.getValorTotal()).isEqualByComparingTo("750.00");
        assertThat(gravadas.get(1).getObservacao()).isEqualTo("Correção da compra nº 5: Cobre mel preço R$ 13,00 → R$ 15,00");
    }

    @Test
    void naoDiminuiOPesoSeOMaterialJaSaiuDoEstoque() {
        Compra c = compraRegistrada();
        cobre.setQuantidadeAtual(new BigDecimal("30"));

        assertThatThrownBy(() -> service.corrigirItem(5L, 30L, correcao("10", "13.00", null)))
                .isInstanceOf(EstoqueInsuficienteException.class)
                .hasMessageContaining("só restam 30 kg");
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("30");
        assertThat(c.getValorTotal()).isEqualByComparingTo("650.00");
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void correcaoSemMudancaEhRecusada() {
        compraRegistrada();

        assertThatThrownBy(() -> service.corrigirItem(5L, 30L, correcao("50.00", "13", null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Nada mudou");
    }

    @Test
    void operadorNaoCorrigeCompraDeOutroUsuarioNemCancelada() {
        Compra c = compraRegistrada();
        c.setUsuario(Usuario.builder().id(99L).nome("Outro").role(Role.OPERADOR).build());
        assertThatThrownBy(() -> service.corrigirItem(5L, 30L, correcao("60", "13.00", null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("administrador");

        c.setCancelada(true);
        assertThatThrownBy(() -> service.corrigirItem(5L, 30L, correcao("60", "13.00", null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cancelada");
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("150");
    }

    @Test
    void itemDeOutraCompraNaoEhEncontrado() {
        compraRegistrada();

        assertThatThrownBy(() -> service.corrigirItem(5L, 999L, correcao("60", "13.00", null)))
                .isInstanceOf(com.sucatanet.api.domain.exception.ResourceNotFoundException.class);
    }

    @Test
    void cancelarDepoisDeCorrigirDevolveOPesoCorrigido() {
        Compra c = compraRegistrada();
        service.corrigirItem(5L, 30L, correcao("60", "13.00", null));
        // As movimentações da compra agora são as gravadas na correção
        MovimentacaoEstoque antiga = gravadas.get(2);
        MovimentacaoEstoque nova = gravadas.get(0);
        nova.setId(31L);
        when(movimentacaoRepository.findByCompraIdOrderByIdAsc(5L)).thenReturn(List.of(antiga, nova, gravadas.get(1)));
        gravadas.clear();

        service.cancelar(5L, null);

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("100");
        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("10.00");
        assertThat(gravadas).hasSize(1);
        assertThat(gravadas.get(0).getQuantidade()).isEqualByComparingTo("60");
        assertThat(c.getCancelada()).isTrue();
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

        CompraResponse paga = service.alterarPagamento(5L, StatusPagamento.PAGO);
        assertThat(c.getStatusPagamento()).isEqualTo(StatusPagamento.PAGO);
        assertThat(c.getPagoEm()).isNotNull();
        assertThat(paga.getPagoPorNome()).isEqualTo("Operador");

        service.alterarPagamento(5L, StatusPagamento.PENDENTE);
        assertThat(c.getPagoEm()).isNull();
        assertThat(c.getPagoPor()).isNull();
    }

    @Test
    void pagarVariasMarcaTodasEGuardaQuemPagou() {
        Compra a = Compra.builder().id(10L).statusPagamento(StatusPagamento.PENDENTE).cancelada(false)
                .valorTotal(new BigDecimal("100.00")).usuario(operador).build();
        Compra b = Compra.builder().id(11L).statusPagamento(StatusPagamento.PENDENTE).cancelada(false)
                .valorTotal(new BigDecimal("50.00")).usuario(operador).build();
        when(compraRepository.findByIdComLock(10L)).thenReturn(Optional.of(a));
        when(compraRepository.findByIdComLock(11L)).thenReturn(Optional.of(b));
        when(movimentacaoRepository.findByCompraIds(anyList())).thenReturn(List.of());

        List<CompraResponse> pagas = service.pagarVarias(List.of(11L, 10L, 11L));

        assertThat(pagas).hasSize(2);
        assertThat(List.of(a, b)).allSatisfy(c -> {
            assertThat(c.getStatusPagamento()).isEqualTo(StatusPagamento.PAGO);
            assertThat(c.getPagoPor()).isSameAs(operador);
            assertThat(c.getPagoEm()).isNotNull();
        });
    }

    @Test
    void pagarVariasComUmaCanceladaNaoAlteraNenhuma() {
        Compra a = Compra.builder().id(10L).statusPagamento(StatusPagamento.PENDENTE).cancelada(false).build();
        Compra b = Compra.builder().id(11L).statusPagamento(StatusPagamento.PENDENTE).cancelada(true).build();
        when(compraRepository.findByIdComLock(10L)).thenReturn(Optional.of(a));
        when(compraRepository.findByIdComLock(11L)).thenReturn(Optional.of(b));

        assertThatThrownBy(() -> service.pagarVarias(List.of(10L, 11L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("nº 11");
        assertThat(a.getStatusPagamento()).isEqualTo(StatusPagamento.PENDENTE);
    }

    @Test
    void pendentesSaoAgrupadasPorVendedorSemDiferenciarMaiusculas() {
        when(compraRepository.findPendentes()).thenReturn(List.of(
                Compra.builder().id(1L).vendedorNome("joão").chavePix("pix-antigo").valorTotal(new BigDecimal("100.00"))
                        .dataCompra(LocalDateTime.of(2026, 11, 28, 12, 0)).build(),
                Compra.builder().id(2L).vendedorNome("Maria").valorTotal(new BigDecimal("500.00"))
                        .dataCompra(LocalDateTime.of(2026, 11, 29, 12, 0)).build(),
                Compra.builder().id(3L).vendedorNome(" João ").chavePix("pix-novo").valorTotal(new BigDecimal("50.50"))
                        .dataCompra(LocalDateTime.of(2026, 12, 1, 12, 0)).build(),
                Compra.builder().id(4L).valorTotal(new BigDecimal("10.00"))
                        .dataCompra(LocalDateTime.of(2026, 12, 1, 13, 0)).build()));

        List<com.sucatanet.api.application.dto.PendenciaVendedor> grupos = service.pendentesPorVendedor();

        assertThat(grupos).hasSize(3);
        assertThat(grupos.get(0).getVendedorNome()).isEqualTo("Maria");
        var joao = grupos.get(1);
        assertThat(joao.getVendedorNome()).isEqualTo("João");
        assertThat(joao.getChavePix()).isEqualTo("pix-novo");
        assertThat(joao.getQuantidade()).isEqualTo(2);
        assertThat(joao.getValor()).isEqualByComparingTo("150.50");
        assertThat(joao.getCompraIds()).containsExactly(1L, 3L);
        assertThat(joao.getDesde()).isEqualTo(Instant.parse("2026-11-28T12:00:00Z"));
        assertThat(grupos.get(2).getVendedorNome()).isNull();
    }

    @Test
    void ultimoPrecoPegaACompraMaisRecenteDeCadaMaterialEDoVendedor() {
        Compra c = Compra.builder().id(1L).build();
        MovimentacaoEstoque cobreHoje = MovimentacaoEstoque.builder().material(cobre).compra(c)
                .precoUnitario(new BigDecimal("39.00")).createdAt(LocalDateTime.of(2026, 12, 2, 12, 0)).build();
        MovimentacaoEstoque cobreOntem = MovimentacaoEstoque.builder().material(cobre).compra(c)
                .precoUnitario(new BigDecimal("38.00")).createdAt(LocalDateTime.of(2026, 12, 1, 12, 0)).build();
        MovimentacaoEstoque ferroAntes = MovimentacaoEstoque.builder().material(ferro).compra(c)
                .precoUnitario(new BigDecimal("1.10")).createdAt(LocalDateTime.of(2026, 11, 30, 12, 0)).build();
        when(movimentacaoRepository.findItensDeCompraRecentes(isNull(), any()))
                .thenReturn(List.of(cobreHoje, cobreOntem, ferroAntes));
        when(movimentacaoRepository.findItensDeCompraRecentes(eq("joão"), any()))
                .thenReturn(List.of(cobreOntem));

        var precos = service.ultimosPrecos(" João ");

        assertThat(precos).hasSize(2);
        assertThat(precos.get(0).getMaterialId()).isEqualTo(1L);
        assertThat(precos.get(0).getPreco()).isEqualByComparingTo("39.00");
        assertThat(precos.get(0).getPrecoVendedor()).isEqualByComparingTo("38.00");
        assertThat(precos.get(1).getPreco()).isEqualByComparingTo("1.10");
        assertThat(precos.get(1).getPrecoVendedor()).isNull();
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
