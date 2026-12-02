package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.DashboardResponse;
import com.sucatanet.api.application.dto.MaterialResponse;
import com.sucatanet.api.application.dto.MovimentacaoResponse;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final MaterialRepository materialRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final FusoHorario fuso;

    @Transactional(readOnly = true)
    public DashboardResponse obterDashboard() {
        long totalMateriais = materialRepository.countAtivos();
        long totalAlertas = materialRepository.countEmAlerta();

        List<MaterialResponse> materiaisEmAlerta = materialRepository.findMateriaisEmAlerta()
                .stream()
                .map(MaterialResponse::fromEntity)
                .collect(Collectors.toList());

        List<MovimentacaoResponse> ultimasMovimentacoes = movimentacaoRepository
                .findUltimas(PageRequest.of(0, 10))
                .stream()
                .map(MovimentacaoResponse::fromEntity)
                .collect(Collectors.toList());

        LocalDate hoje = fuso.hoje();
        List<MovimentacaoEstoque> comprasHoje = movimentacaoRepository.findParaRelatorio(
                TipoMovimentacao.ENTRADA, fuso.inicioDoDiaUtc(hoje), fuso.inicioDoDiaUtc(hoje.plusDays(1)), null);
        BigDecimal valorComprasHoje = comprasHoje.stream()
                .map(m -> m.getQuantidade().multiply(m.getPrecoUnitario() != null ? m.getPrecoUnitario() : BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal valorTotal = materialRepository.sumValorTotalEstoque().setScale(2, RoundingMode.HALF_UP);

        return DashboardResponse.builder()
                .totalMateriais(totalMateriais)
                .totalAlertas(totalAlertas)
                .materiaisEmAlerta(materiaisEmAlerta)
                .ultimasMovimentacoes(ultimasMovimentacoes)
                .comprasHoje(comprasHoje.size())
                .valorComprasHoje(valorComprasHoje)
                .valorTotalEstoque(valorTotal)
                .build();
    }
}
