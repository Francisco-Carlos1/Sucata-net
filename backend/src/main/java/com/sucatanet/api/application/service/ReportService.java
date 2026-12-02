package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.MaterialReportItem;
import com.sucatanet.api.application.dto.ReportResponse;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;

    @Transactional(readOnly = true)
    public ReportResponse getRelatorioCompras(String periodo) {
        LocalDateTime dataInicio;
        if ("SEMANA".equalsIgnoreCase(periodo)) {
            dataInicio = LocalDateTime.now().minusDays(7);
        } else if ("MES".equalsIgnoreCase(periodo)) {
            dataInicio = LocalDateTime.now().minusDays(30);
        } else {
            throw new IllegalArgumentException("Período inválido. Use SEMANA ou MES.");
        }

        LocalDateTime dataFim = LocalDateTime.now();
        List<Object[]> resultados = movimentacaoEstoqueRepository.findComprasAgregadasPorMaterial(dataInicio);

        List<MaterialReportItem> itens = new ArrayList<>();
        BigDecimal totalQuantidadeGeral = BigDecimal.ZERO;
        BigDecimal valorEstimadoGeral = BigDecimal.ZERO;
        int totalMovimentacoesGeral = 0;

        for (Object[] row : resultados) {
            Long materialId = (Long) row[0];
            String materialNome = (String) row[1];
            
            // Handle UnidadeMedida enum vs string
            String unidadeMedidaStr = "";
            if (row[2] instanceof UnidadeMedida) {
                unidadeMedidaStr = ((UnidadeMedida) row[2]).name();
            } else if (row[2] instanceof String) {
                unidadeMedidaStr = (String) row[2];
            }

            BigDecimal quantidade = toBigDecimal(row[3]);
            int totalEntradas = ((Number) row[4]).intValue();
            BigDecimal valorTotal = toBigDecimal(row[5]).setScale(2, RoundingMode.HALF_UP);
            BigDecimal custoMedioAtual = toBigDecimal(row[6]).setScale(2, RoundingMode.HALF_UP);

            BigDecimal precoMedioCompra = quantidade.signum() > 0
                    ? valorTotal.divide(quantidade, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            itens.add(MaterialReportItem.builder()
                    .materialId(materialId)
                    .materialNome(materialNome)
                    .unidadeMedida(unidadeMedidaStr)
                    .quantidade(quantidade)
                    .totalEntradas(totalEntradas)
                    .precoMedioCompra(precoMedioCompra)
                    .valorTotal(valorTotal)
                    .custoMedioAtual(custoMedioAtual)
                    .build());

            totalQuantidadeGeral = totalQuantidadeGeral.add(quantidade);
            valorEstimadoGeral = valorEstimadoGeral.add(valorTotal);
            totalMovimentacoesGeral += totalEntradas;
        }

        return ReportResponse.builder()
                .periodo(periodo.toUpperCase())
                .dataInicio(dataInicio)
                .dataFim(dataFim)
                .totalQuantidade(totalQuantidadeGeral)
                .totalMateriais(itens.size())
                .totalMovimentacoes(totalMovimentacoesGeral)
                .valorTotal(valorEstimadoGeral)
                .itens(itens)
                .build();
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
