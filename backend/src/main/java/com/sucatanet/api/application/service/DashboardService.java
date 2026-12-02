package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.DashboardResponse;
import com.sucatanet.api.application.dto.MaterialResponse;
import com.sucatanet.api.application.dto.MovimentacaoResponse;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final MaterialRepository materialRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;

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

        BigDecimal precoMedio = materialRepository.avgPrecoMateriais();
        BigDecimal valorTotal = materialRepository.sumValorTotalEstoque()
                .setScale(2, java.math.RoundingMode.HALF_UP);

        return DashboardResponse.builder()
                .totalMateriais(totalMateriais)
                .totalAlertas(totalAlertas)
                .materiaisEmAlerta(materiaisEmAlerta)
                .ultimasMovimentacoes(ultimasMovimentacoes)
                .precoMedioMateriais(precoMedio)
                .valorTotalEstoque(valorTotal)
                .build();
    }
}
