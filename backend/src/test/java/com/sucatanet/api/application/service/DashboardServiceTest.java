package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.DashboardResponse;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private MaterialRepository materialRepository;
    @Mock
    private MovimentacaoEstoqueRepository movimentacaoRepository;

    @Test
    void comprasDeHojeSaoSomadasNoHorarioDeBrasilia() {
        // 02/12/2026 às 01:00 UTC ainda é 01/12 em Brasília
        FusoHorario fuso = new FusoHorario(ZoneId.of("America/Sao_Paulo"),
                Clock.fixed(Instant.parse("2026-12-02T01:00:00Z"), ZoneOffset.UTC));
        DashboardService service = new DashboardService(materialRepository, movimentacaoRepository, fuso);

        Material cobre = Material.builder().nome("Cobre").unidadeMedida(UnidadeMedida.KG).build();
        when(materialRepository.sumValorTotalEstoque()).thenReturn(new BigDecimal("1350.0000"));
        when(movimentacaoRepository.findUltimas(any())).thenReturn(List.of());
        when(materialRepository.findMateriaisEmAlerta()).thenReturn(List.of());
        when(movimentacaoRepository.findParaRelatorio(eq(TipoMovimentacao.ENTRADA),
                eq(LocalDateTime.parse("2026-12-01T03:00:00")), eq(LocalDateTime.parse("2026-12-02T03:00:00")), isNull()))
                .thenReturn(List.of(
                        MovimentacaoEstoque.builder().material(cobre).quantidade(new BigDecimal("100")).precoUnitario(new BigDecimal("10.00")).build(),
                        MovimentacaoEstoque.builder().material(cobre).quantidade(new BigDecimal("50")).precoUnitario(new BigDecimal("13.00")).build()));

        DashboardResponse r = service.obterDashboard();

        assertThat(r.getComprasHoje()).isEqualTo(2);
        assertThat(r.getValorComprasHoje()).isEqualByComparingTo("1650.00");
        assertThat(r.getValorTotalEstoque()).isEqualByComparingTo("1350.00");
    }

    @Test
    void compraComVariosMateriaisContaUmaVez() {
        com.sucatanet.api.domain.model.Compra c1 = com.sucatanet.api.domain.model.Compra.builder().id(1L).build();
        com.sucatanet.api.domain.model.Compra c2 = com.sucatanet.api.domain.model.Compra.builder().id(2L).build();
        List<MovimentacaoEstoque> entradas = List.of(
                MovimentacaoEstoque.builder().compra(c1).build(),
                MovimentacaoEstoque.builder().compra(c1).build(),
                MovimentacaoEstoque.builder().compra(c1).build(),
                MovimentacaoEstoque.builder().compra(c2).build(),
                MovimentacaoEstoque.builder().build());

        assertThat(DashboardService.contarCompras(entradas)).isEqualTo(3);
    }
}
