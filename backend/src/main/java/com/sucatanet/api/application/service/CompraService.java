package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.CompraRequest;
import com.sucatanet.api.application.dto.CompraResponse;
import com.sucatanet.api.application.dto.ComprasPendentesResponse;
import com.sucatanet.api.application.dto.VendedorSugestao;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.FormaPagamento;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.StatusPagamento;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.CompraRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompraService {

    /** Máximo de compras devolvidas numa busca. */
    static final int LIMITE_LISTA = 500;
    private static final int LIMITE_SUGESTOES = 100;

    private final CompraRepository compraRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final MovimentacaoService movimentacaoService;
    private final AuthService authService;
    private final FusoHorario fuso;

    /**
     * Registra a compra e uma entrada de estoque por material, tudo ou nada: se um item falhar,
     * nada é gravado.
     */
    @Transactional
    public CompraResponse registrar(CompraRequest request) {
        Usuario usuario = authService.getAuthenticatedUsuario();

        // Trava os materiais sempre na mesma ordem (por id) para duas compras simultâneas não se bloquearem
        Map<Long, Material> materiais = new TreeMap<>();
        request.getItens().stream().map(CompraRequest.Item::getMaterialId).sorted().distinct()
                .forEach(id -> materiais.put(id, movimentacaoService.buscarComLock(id)));

        Compra compra = compraRepository.save(Compra.builder()
                .vendedorNome(limpar(request.getVendedorNome()))
                .chavePix(limpar(request.getChavePix()))
                .formaPagamento(request.getFormaPagamento())
                .statusPagamento(request.getStatusPagamento())
                .observacao(limpar(request.getObservacao()))
                .usuario(usuario)
                .pagoEm(request.getStatusPagamento() == StatusPagamento.PAGO ? agoraUtc() : null)
                .build());

        List<MovimentacaoEstoque> movimentacoes = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (CompraRequest.Item item : request.getItens()) {
            MovimentacaoEstoque mov = movimentacaoService.registrarEntradaDeCompra(
                    compra, materiais.get(item.getMaterialId()), usuario, item.getQuantidade(), item.getPrecoUnitario());
            movimentacoes.add(mov);
            total = total.add(CompraResponse.valorItem(item.getQuantidade(), item.getPrecoUnitario()));
        }
        compra.setValorTotal(total);
        compraRepository.save(compra);

        log.info("Compra nº {} registrada: {} itens, R$ {}, {}", compra.getId(), movimentacoes.size(), total,
                compra.getStatusPagamento());
        return CompraResponse.from(compra, movimentacoes);
    }

    /**
     * Busca compras. Datas no horário de Brasília (inclusive); sem datas, não limita o período.
     * {@code canceladas = true} mostra só as canceladas; caso contrário, só as válidas.
     */
    @Transactional(readOnly = true)
    public List<CompraResponse> listar(String busca, LocalDate inicio, LocalDate fim, Long materialId,
                                       FormaPagamento forma, StatusPagamento status, boolean canceladas) {
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new BusinessException("A data final não pode ser anterior à data inicial.");
        }
        String termo = busca == null || busca.isBlank() ? null : busca.trim().toLowerCase(Locale.ROOT);
        Long numero = termo == null ? null : numeroDaBusca(termo);

        List<Compra> compras = compraRepository.buscar(canceladas,
                inicio != null ? fuso.inicioDoDiaUtc(inicio) : null,
                fim != null ? fuso.inicioDoDiaUtc(fim.plusDays(1)) : null,
                forma, status, materialId,
                termo == null ? null : "%" + termo.replace("%", "").replace("_", "") + "%",
                numero,
                PageRequest.of(0, LIMITE_LISTA));
        return comItens(compras);
    }

    @Transactional(readOnly = true)
    public CompraResponse buscarPorId(Long id) {
        Compra compra = compraRepository.findDetalhe(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compra não encontrada: nº " + id));
        return comItens(List.of(compra)).get(0);
    }

    @Transactional
    public CompraResponse alterarPagamento(Long id, StatusPagamento status) {
        Compra compra = compraRepository.findByIdComLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compra não encontrada: nº " + id));
        if (Boolean.TRUE.equals(compra.getCancelada())) {
            throw new BusinessException("Esta compra foi cancelada.");
        }
        if (compra.getStatusPagamento() != status) {
            compra.setStatusPagamento(status);
            compra.setPagoEm(status == StatusPagamento.PAGO ? agoraUtc() : null);
            compraRepository.save(compra);
            log.info("Compra nº {} marcada como {}", id, status);
        }
        return buscarPorId(id);
    }

    /**
     * Cancela a compra: devolve o estoque de cada material (desfazendo o custo médio) e guarda
     * quem cancelou. A compra continua no histórico, marcada como cancelada.
     */
    @Transactional
    public CompraResponse cancelar(Long id, String motivo) {
        Usuario usuario = authService.getAuthenticatedUsuario();
        Compra compra = compraRepository.findByIdComLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compra não encontrada: nº " + id));
        if (Boolean.TRUE.equals(compra.getCancelada())) {
            throw new BusinessException("Esta compra já foi cancelada.");
        }

        // Sem carregar os materiais aqui: eles são lidos já travados logo abaixo, com o estoque atual
        List<MovimentacaoEstoque> entradas = movimentacaoRepository.findByCompraIdOrderByIdAsc(id).stream()
                .filter(m -> m.getTipo() == TipoMovimentacao.ENTRADA)
                .toList();
        Map<Long, Material> materiais = new TreeMap<>();
        entradas.stream().map(m -> m.getMaterial().getId()).sorted().distinct()
                .forEach(mid -> materiais.put(mid, movimentacaoService.buscarComLock(mid)));

        // Desfaz na ordem inversa da compra, para o custo médio voltar exatamente ao que era
        for (int i = entradas.size() - 1; i >= 0; i--) {
            MovimentacaoEstoque entrada = entradas.get(i);
            movimentacaoService.estornarEntradaDeCompra(compra, entrada,
                    materiais.get(entrada.getMaterial().getId()), usuario);
        }

        compra.setCancelada(true);
        compra.setCanceladaEm(agoraUtc());
        compra.setCanceladaPor(usuario);
        compra.setMotivoCancelamento(limpar(motivo));
        compraRepository.save(compra);
        log.info("Compra nº {} cancelada por {}", id, usuario.getLogin());
        return buscarPorId(id);
    }

    @Transactional(readOnly = true)
    public ComprasPendentesResponse pendentes() {
        List<Object[]> linhas = compraRepository.resumoPendentes();
        Object[] r = linhas.isEmpty() ? new Object[]{0L, BigDecimal.ZERO} : linhas.get(0);
        long quantidade = r[0] == null ? 0 : ((Number) r[0]).longValue();
        BigDecimal valor = r[1] == null ? BigDecimal.ZERO : new BigDecimal(r[1].toString());
        return new ComprasPendentesResponse(quantidade, valor.setScale(2, java.math.RoundingMode.HALF_UP));
    }

    /** Vendedores já usados (mais recentes primeiro, sem repetir nome), com a última chave Pix de cada um. */
    @Transactional(readOnly = true)
    public List<VendedorSugestao> vendedores() {
        Map<String, VendedorSugestao> porNome = new LinkedHashMap<>();
        for (Compra c : compraRepository.findRecentesComVendedor(PageRequest.of(0, 1000))) {
            String chave = c.getVendedorNome().trim().toLowerCase(Locale.ROOT);
            VendedorSugestao atual = porNome.get(chave);
            if (atual == null) {
                if (porNome.size() < LIMITE_SUGESTOES) porNome.put(chave, new VendedorSugestao(c.getVendedorNome(), c.getChavePix()));
            } else if (atual.getChavePix() == null && c.getChavePix() != null) {
                atual.setChavePix(c.getChavePix());
            }
        }
        return new ArrayList<>(porNome.values());
    }

    private List<CompraResponse> comItens(List<Compra> compras) {
        if (compras.isEmpty()) return List.of();
        Map<Long, List<MovimentacaoEstoque>> porCompra = movimentacaoRepository
                .findByCompraIds(compras.stream().map(Compra::getId).toList()).stream()
                .collect(Collectors.groupingBy(m -> m.getCompra().getId()));
        return compras.stream()
                .map(c -> CompraResponse.from(c, porCompra.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    /** "12" ou "nº 12" → 12; texto que não é número → nulo. */
    private static Long numeroDaBusca(String termo) {
        String digitos = termo.replaceFirst("^(n[º°o.]?\\s*)", "").trim();
        if (!digitos.matches("\\d{1,18}")) return null;
        return Long.parseLong(digitos);
    }

    private static String limpar(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static LocalDateTime agoraUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
