package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.PosicaoEstoqueResponse;
import com.sucatanet.api.application.dto.RelatorioMovimentacoesResponse;
import com.sucatanet.api.application.dto.RelatorioMovimentacoesResponse.Item;
import com.sucatanet.api.application.dto.RelatorioMovimentacoesResponse.ResumoMaterial;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReportService {

    /** Limite de um período, para evitar consultas gigantes por engano. */
    static final int MAX_DIAS = 366;

    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final MaterialRepository materialRepository;
    private final FusoHorario fuso;

    /**
     * Compras (ENTRADA) ou saídas (SAIDA) entre {@code inicio} e {@code fim}, ambos inclusive e no
     * horário de Brasília. Sem datas, usa o dia de hoje.
     */
    @Transactional(readOnly = true)
    public RelatorioMovimentacoesResponse gerarRelatorioMovimentacoes(TipoMovimentacao tipo, LocalDate inicio,
                                                                     LocalDate fim, Long materialId) {
        if (tipo != TipoMovimentacao.ENTRADA && tipo != TipoMovimentacao.SAIDA) {
            throw new BusinessException("Relatório disponível apenas para compras (ENTRADA) e saídas (SAIDA).");
        }
        LocalDate hoje = fuso.hoje();
        LocalDate de = inicio != null ? inicio : (fim != null ? fim : hoje);
        LocalDate ate = fim != null ? fim : (inicio != null ? inicio : hoje);
        if (ate.isBefore(de)) {
            throw new BusinessException("A data final não pode ser anterior à data inicial.");
        }
        if (ChronoUnit.DAYS.between(de, ate) + 1 > MAX_DIAS) {
            throw new BusinessException("O período máximo do relatório é de " + MAX_DIAS + " dias.");
        }

        String materialNome = null;
        if (materialId != null) {
            materialNome = materialRepository.findById(materialId)
                    .map(Material::getNome)
                    .orElseThrow(() -> new ResourceNotFoundException("Material não encontrado com id: " + materialId));
        }

        List<MovimentacaoEstoque> movimentacoes = movimentacaoRepository.findParaRelatorio(
                tipo, fuso.inicioDoDiaUtc(de), fuso.inicioDoDiaUtc(ate.plusDays(1)), materialId);

        boolean compras = tipo == TipoMovimentacao.ENTRADA;
        List<Item> itens = new ArrayList<>();
        Map<Long, ResumoMaterial> resumoPorMaterial = new LinkedHashMap<>();
        BigDecimal totalKg = BigDecimal.ZERO;
        BigDecimal totalUn = BigDecimal.ZERO;
        BigDecimal valorTotal = BigDecimal.ZERO;

        for (MovimentacaoEstoque m : movimentacoes) {
            Material mat = m.getMaterial();
            BigDecimal valor = compras ? valorDaCompra(m) : null;
            Compra compra = compras ? m.getCompra() : null;

            itens.add(Item.builder()
                    .id(m.getId())
                    .dataHora(FusoHorario.utcParaInstant(m.getCreatedAt()))
                    .materialId(mat.getId())
                    .materialNome(mat.getNome())
                    .unidadeMedida(mat.getUnidadeMedida().name())
                    .quantidade(m.getQuantidade())
                    .precoUnitario(compras ? m.getPrecoUnitario() : null)
                    .valorTotal(valor)
                    .usuarioNome(m.getUsuario().getNome())
                    .observacao(m.getObservacao())
                    .compraId(compra != null ? compra.getId() : null)
                    .vendedorNome(compra != null ? compra.getVendedorNome() : null)
                    .situacaoPagamento(compra != null ? compra.getStatusPagamento().getDescricao() : null)
                    .build());

            ResumoMaterial r = resumoPorMaterial.computeIfAbsent(mat.getId(), id -> ResumoMaterial.builder()
                    .materialId(id)
                    .materialNome(mat.getNome())
                    .unidadeMedida(mat.getUnidadeMedida().name())
                    .quantidade(BigDecimal.ZERO)
                    .movimentacoes(0)
                    .valorTotal(compras ? BigDecimal.ZERO : null)
                    .custoMedioAtual(escala2(mat.getCustoMedio()))
                    .build());
            r.setQuantidade(r.getQuantidade().add(m.getQuantidade()));
            r.setMovimentacoes(r.getMovimentacoes() + 1);
            if (compras) {
                r.setValorTotal(r.getValorTotal().add(valor));
                valorTotal = valorTotal.add(valor);
            }

            if (mat.getUnidadeMedida() == UnidadeMedida.KG) {
                totalKg = totalKg.add(m.getQuantidade());
            } else {
                totalUn = totalUn.add(m.getQuantidade());
            }
        }

        List<ResumoMaterial> resumo = new ArrayList<>(resumoPorMaterial.values());
        resumo.sort(Comparator.comparing(ResumoMaterial::getMaterialNome, String.CASE_INSENSITIVE_ORDER));
        if (compras) {
            for (ResumoMaterial r : resumo) {
                r.setPrecoMedio(r.getQuantidade().signum() > 0
                        ? r.getValorTotal().divide(r.getQuantidade(), 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO);
            }
        }

        return RelatorioMovimentacoesResponse.builder()
                .tipo(tipo)
                .inicio(de)
                .fim(ate)
                .materialId(materialId)
                .materialNome(materialNome)
                .totalMovimentacoes(itens.size())
                .totalMateriais(resumo.size())
                .totalKg(totalKg)
                .totalUn(totalUn)
                .valorTotal(compras ? valorTotal : null)
                .resumo(resumo)
                .itens(itens)
                .build();
    }

    /** Situação atual do estoque de todos os materiais ativos, a custo médio. */
    @Transactional(readOnly = true)
    public PosicaoEstoqueResponse gerarPosicaoEstoque() {
        List<PosicaoEstoqueResponse.Item> itens = materialRepository.findByAtivoTrueOrderByNomeAsc().stream()
                .map(m -> PosicaoEstoqueResponse.Item.builder()
                        .materialId(m.getId())
                        .materialNome(m.getNome())
                        .unidadeMedida(m.getUnidadeMedida().name())
                        .quantidade(m.getQuantidadeAtual())
                        .estoqueMinimo(m.getEstoqueMinimo())
                        .custoMedio(escala2(m.getCustoMedio()))
                        .valorEstoque(m.getValorEstoque())
                        .emAlerta(m.isEmAlerta())
                        .build())
                .toList();

        BigDecimal valorTotal = itens.stream()
                .map(PosicaoEstoqueResponse.Item::getValorEstoque)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return PosicaoEstoqueResponse.builder()
                .geradoEm(Instant.now())
                .totalMateriais(itens.size())
                .totalEmAlerta((int) itens.stream().filter(PosicaoEstoqueResponse.Item::isEmAlerta).count())
                .valorTotal(valorTotal)
                .itens(itens)
                .build();
    }

    private static BigDecimal valorDaCompra(MovimentacaoEstoque m) {
        BigDecimal preco = m.getPrecoUnitario() != null ? m.getPrecoUnitario() : BigDecimal.ZERO;
        return m.getQuantidade().multiply(preco).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal escala2(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2) : v.setScale(2, RoundingMode.HALF_UP);
    }
}
