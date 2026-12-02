package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.PosicaoEstoqueResponse;
import com.sucatanet.api.application.dto.RelatorioMovimentacoesResponse;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private MovimentacaoEstoqueRepository movimentacaoRepository;
    @Mock
    private MaterialRepository materialRepository;

    /** 02/12/2026 às 01:30 UTC = ainda 01/12/2026, 22:30 em Brasília. */
    private final FusoHorario fuso = new FusoHorario(ZoneId.of("America/Sao_Paulo"),
            Clock.fixed(Instant.parse("2026-12-02T01:30:00Z"), ZoneOffset.UTC));

    private ReportService service;
    private Usuario operador;
    private Material cobre;
    private Material latas;
    private long sequencia;

    @BeforeEach
    void setUp() {
        service = new ReportService(movimentacaoRepository, materialRepository, fuso);
        operador = Usuario.builder().id(1L).nome("Operador").login("op").role(Role.OPERADOR).build();
        cobre = Material.builder().id(1L).nome("Cobre").unidadeMedida(UnidadeMedida.KG)
                .quantidadeAtual(new BigDecimal("120")).custoMedio(new BigDecimal("11.2500")).build();
        latas = Material.builder().id(2L).nome("Latas").unidadeMedida(UnidadeMedida.UN)
                .quantidadeAtual(new BigDecimal("40")).custoMedio(new BigDecimal("0.35")).build();
    }

    private MovimentacaoEstoque mov(Material m, TipoMovimentacao tipo, String qtd, String preco, String utc) {
        return MovimentacaoEstoque.builder().id(++sequencia).material(m).usuario(operador).tipo(tipo)
                .quantidade(new BigDecimal(qtd)).precoUnitario(preco == null ? null : new BigDecimal(preco))
                .createdAt(LocalDateTime.parse(utc)).build();
    }

    @Test
    void semDatasUsaOHojeDeBrasiliaEConverteOIntervaloParaUtc() {
        when(movimentacaoRepository.findParaRelatorio(any(), any(), any(), any())).thenReturn(List.of());

        RelatorioMovimentacoesResponse r = service.gerarRelatorioMovimentacoes(TipoMovimentacao.ENTRADA, null, null, null);

        // No servidor (UTC) já é dia 02, mas em Brasília ainda é dia 01
        assertThat(r.getInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(r.getFim()).isEqualTo(LocalDate.of(2026, 12, 1));
        // 01/12 00:00 em Brasília = 01/12 03:00 UTC; o fim é exclusivo: 02/12 03:00 UTC
        verify(movimentacaoRepository).findParaRelatorio(eq(TipoMovimentacao.ENTRADA),
                eq(LocalDateTime.parse("2026-12-01T03:00:00")), eq(LocalDateTime.parse("2026-12-02T03:00:00")), isNull());
    }

    @Test
    void comprasTrazemResumoPorMaterialListaETotais() {
        when(movimentacaoRepository.findParaRelatorio(any(), any(), any(), any())).thenReturn(List.of(
                mov(cobre, TipoMovimentacao.ENTRADA, "100", "10.00", "2026-12-01T12:00:00"),
                mov(latas, TipoMovimentacao.ENTRADA, "40", "0.35", "2026-12-01T13:00:00"),
                mov(cobre, TipoMovimentacao.ENTRADA, "50", "13.00", "2026-12-01T14:00:00")));

        RelatorioMovimentacoesResponse r = service.gerarRelatorioMovimentacoes(
                TipoMovimentacao.ENTRADA, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), null);

        assertThat(r.getTotalMovimentacoes()).isEqualTo(3);
        assertThat(r.getTotalMateriais()).isEqualTo(2);
        assertThat(r.getTotalKg()).isEqualByComparingTo("150");
        assertThat(r.getTotalUn()).isEqualByComparingTo("40");
        assertThat(r.getValorTotal()).isEqualByComparingTo("1664.00");   // 1000 + 650 + 14

        RelatorioMovimentacoesResponse.ResumoMaterial resumoCobre = r.getResumo().get(0);
        assertThat(resumoCobre.getMaterialNome()).isEqualTo("Cobre");
        assertThat(resumoCobre.getMovimentacoes()).isEqualTo(2);
        assertThat(resumoCobre.getValorTotal()).isEqualByComparingTo("1650.00");
        assertThat(resumoCobre.getPrecoMedio()).isEqualByComparingTo("11.00");
        assertThat(resumoCobre.getCustoMedioAtual()).isEqualByComparingTo("11.25");

        RelatorioMovimentacoesResponse.Item primeiro = r.getItens().get(0);
        assertThat(primeiro.getValorTotal()).isEqualByComparingTo("1000.00");
        assertThat(primeiro.getUsuarioNome()).isEqualTo("Operador");
        assertThat(primeiro.getDataHora()).isEqualTo(Instant.parse("2026-12-01T12:00:00Z"));
    }

    @Test
    void saidasNaoTemValores() {
        when(movimentacaoRepository.findParaRelatorio(any(), any(), any(), any())).thenReturn(List.of(
                mov(cobre, TipoMovimentacao.SAIDA, "30", null, "2026-12-01T12:00:00")));

        RelatorioMovimentacoesResponse r = service.gerarRelatorioMovimentacoes(
                TipoMovimentacao.SAIDA, LocalDate.of(2026, 12, 1), null, null);

        assertThat(r.getValorTotal()).isNull();
        assertThat(r.getResumo().get(0).getValorTotal()).isNull();
        assertThat(r.getResumo().get(0).getPrecoMedio()).isNull();
        assertThat(r.getItens().get(0).getPrecoUnitario()).isNull();
        assertThat(r.getTotalKg()).isEqualByComparingTo("30");
    }

    @Test
    void filtroPorMaterialTrazONome() {
        when(materialRepository.findById(1L)).thenReturn(Optional.of(cobre));
        when(movimentacaoRepository.findParaRelatorio(any(), any(), any(), eq(1L))).thenReturn(List.of());

        RelatorioMovimentacoesResponse r = service.gerarRelatorioMovimentacoes(
                TipoMovimentacao.ENTRADA, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 1L);

        assertThat(r.getMaterialNome()).isEqualTo("Cobre");
    }

    @Test
    void periodoInvertidoEhRecusado() {
        assertThatThrownBy(() -> service.gerarRelatorioMovimentacoes(TipoMovimentacao.ENTRADA,
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void periodoMaiorQueUmAnoEhRecusado() {
        assertThatThrownBy(() -> service.gerarRelatorioMovimentacoes(TipoMovimentacao.ENTRADA,
                LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void ajustesNaoTemRelatorio() {
        assertThatThrownBy(() -> service.gerarRelatorioMovimentacoes(TipoMovimentacao.AJUSTE_NEGATIVO, null, null, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void posicaoDoEstoqueSomaValoresEContaAlertas() {
        latas.setEstoqueMinimo(new BigDecimal("50"));   // 40 un < 50: em alerta
        when(materialRepository.findByAtivoTrueOrderByNomeAsc()).thenReturn(List.of(cobre, latas));

        PosicaoEstoqueResponse r = service.gerarPosicaoEstoque();

        assertThat(r.getTotalMateriais()).isEqualTo(2);
        assertThat(r.getTotalEmAlerta()).isEqualTo(1);
        assertThat(r.getValorTotal()).isEqualByComparingTo("1364.00");   // 120×11,25 + 40×0,35
        assertThat(r.getItens().get(0).getCustoMedio()).isEqualByComparingTo("11.25");
    }
}
