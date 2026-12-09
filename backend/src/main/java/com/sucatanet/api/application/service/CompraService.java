package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.CompraRequest;
import com.sucatanet.api.application.dto.CompraResponse;
import com.sucatanet.api.application.dto.ComprasPendentesResponse;
import com.sucatanet.api.application.dto.CorrecaoItemRequest;
import com.sucatanet.api.application.dto.PendenciaVendedor;
import com.sucatanet.api.application.dto.UltimoPreco;
import com.sucatanet.api.application.dto.VendedorSugestao;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.FormaPagamento;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.Role;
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
    /** Quantos dias para trás uma compra pode ser lançada. */
    static final int DIAS_RETROATIVOS = 7;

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
        LocalDateTime dataCompra = momentoDaCompra(request.getDataCompra());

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
                .dataCompra(dataCompra)
                .pagoEm(request.getStatusPagamento() == StatusPagamento.PAGO ? fuso.agoraUtc() : null)
                .pagoPor(request.getStatusPagamento() == StatusPagamento.PAGO ? usuario : null)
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
        CompraResponse resposta = CompraResponse.from(compra, movimentacoes);
        resposta.setPodeCancelar(podeCancelar(compra, usuario));
        return resposta;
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
        Usuario usuario = authService.getAuthenticatedUsuario();
        Compra compra = compraRepository.findByIdComLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compra não encontrada: nº " + id));
        if (Boolean.TRUE.equals(compra.getCancelada())) {
            throw new BusinessException("Esta compra foi cancelada.");
        }
        if (compra.getStatusPagamento() != status) {
            compra.setStatusPagamento(status);
            compra.setPagoEm(status == StatusPagamento.PAGO ? fuso.agoraUtc() : null);
            compra.setPagoPor(status == StatusPagamento.PAGO ? usuario : null);
            compraRepository.save(compra);
            log.info("Compra nº {} marcada como {} por {}", id, status, usuario.getLogin());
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
        if (!podeCancelar(compra, usuario)) {
            throw new BusinessException("Só o administrador pode cancelar esta compra. "
                    + "Quem registrou a compra pode cancelar apenas no mesmo dia.");
        }

        // Sem carregar os materiais aqui: eles são lidos já travados logo abaixo, com o estoque atual
        List<MovimentacaoEstoque> entradas = movimentacaoRepository.findByCompraIdOrderByIdAsc(id).stream()
                .filter(m -> m.getTipo() == TipoMovimentacao.ENTRADA && !Boolean.TRUE.equals(m.getSubstituida()))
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
        compra.setCanceladaEm(fuso.agoraUtc());
        compra.setCanceladaPor(usuario);
        compra.setMotivoCancelamento(limpar(motivo));
        compraRepository.save(compra);
        log.info("Compra nº {} cancelada por {}", id, usuario.getLogin());
        return buscarPorId(id);
    }

    /**
     * Corrige peso e/ou preço de um item da compra. Mesma regra do cancelamento para quem pode
     * (administrador sempre; quem registrou, no mesmo dia). O total da compra é recalculado;
     * a situação do pagamento não muda.
     */
    @Transactional
    public CompraResponse corrigirItem(Long id, Long movimentacaoId, CorrecaoItemRequest request) {
        Usuario usuario = authService.getAuthenticatedUsuario();
        Compra compra = compraRepository.findByIdComLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compra não encontrada: nº " + id));
        if (Boolean.TRUE.equals(compra.getCancelada())) {
            throw new BusinessException("Esta compra foi cancelada.");
        }
        if (!podeCancelar(compra, usuario)) {
            throw new BusinessException("Só o administrador pode corrigir esta compra. "
                    + "Quem registrou a compra pode corrigir apenas no mesmo dia.");
        }

        List<MovimentacaoEstoque> movs = movimentacaoRepository.findByCompraIdOrderByIdAsc(id);
        MovimentacaoEstoque entrada = movs.stream()
                .filter(m -> m.getId().equals(movimentacaoId) && m.getTipo() == TipoMovimentacao.ENTRADA
                        && !Boolean.TRUE.equals(m.getSubstituida()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Item não encontrado nesta compra."));

        BigDecimal novaQtd = request.getQuantidade();
        BigDecimal novoPreco = request.getPrecoUnitario();
        BigDecimal precoAntigo = entrada.getPrecoUnitario() != null ? entrada.getPrecoUnitario() : BigDecimal.ZERO;
        if (novaQtd.compareTo(entrada.getQuantidade()) == 0 && novoPreco.compareTo(precoAntigo) == 0) {
            throw new BusinessException("Nada mudou: o peso e o preço são os mesmos.");
        }

        Material material = movimentacaoService.buscarComLock(entrada.getMaterial().getId());
        MovimentacaoEstoque nova = movimentacaoService.corrigirEntradaDeCompra(compra, entrada, material, usuario,
                novaQtd, novoPreco, limpar(request.getMotivo()));

        // Total = itens válidos de antes (sem o corrigido) + o item corrigido
        BigDecimal total = movs.stream()
                .filter(m -> m.getTipo() == TipoMovimentacao.ENTRADA && !Boolean.TRUE.equals(m.getSubstituida()))
                .map(m -> CompraResponse.valorItem(m.getQuantidade(), m.getPrecoUnitario()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(CompraResponse.valorItem(nova.getQuantidade(), nova.getPrecoUnitario()));
        compra.setValorTotal(total);
        compra.setCorrigidaEm(fuso.agoraUtc());
        compra.setCorrigidaPor(usuario);
        compraRepository.save(compra);
        log.info("Compra nº {}: item {} corrigido por {} (novo total R$ {})", id, movimentacaoId, usuario.getLogin(), total);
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

    /**
     * Marca várias compras como pagas de uma vez (por exemplo, todas de um vendedor). Compras já
     * pagas ficam como estão; se alguma estiver cancelada, nada é alterado.
     */
    @Transactional
    public List<CompraResponse> pagarVarias(List<Long> ids) {
        Usuario usuario = authService.getAuthenticatedUsuario();
        List<Compra> compras = new ArrayList<>();
        for (Long id : new java.util.TreeSet<>(ids)) {
            Compra compra = compraRepository.findByIdComLock(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Compra não encontrada: nº " + id));
            if (Boolean.TRUE.equals(compra.getCancelada())) {
                throw new BusinessException("A compra nº " + id + " foi cancelada. Nenhuma compra foi marcada como paga.");
            }
            compras.add(compra);
        }
        LocalDateTime agora = fuso.agoraUtc();
        int alteradas = 0;
        for (Compra compra : compras) {
            if (compra.getStatusPagamento() != StatusPagamento.PAGO) {
                compra.setStatusPagamento(StatusPagamento.PAGO);
                compra.setPagoEm(agora);
                compra.setPagoPor(usuario);
                compraRepository.save(compra);
                alteradas++;
            }
        }
        log.info("{} compras marcadas como pagas por {}: {}", alteradas, usuario.getLogin(), ids);
        return comItens(compras, usuario);
    }

    /** Compras não pagas agrupadas por vendedor (nome sem diferenciar maiúsculas), maior valor primeiro. */
    @Transactional(readOnly = true)
    public List<PendenciaVendedor> pendentesPorVendedor() {
        Map<String, PendenciaVendedor> grupos = new LinkedHashMap<>();
        for (Compra c : compraRepository.findPendentes()) {
            String nome = limpar(c.getVendedorNome());
            String chave = nome == null ? "" : nome.toLowerCase(Locale.ROOT);
            PendenciaVendedor g = grupos.computeIfAbsent(chave, k -> PendenciaVendedor.builder()
                    .valor(BigDecimal.ZERO)
                    .desde(FusoHorario.utcParaInstant(c.getDataCompra()))
                    .compraIds(new ArrayList<>())
                    .build());
            // Lista vem da mais antiga para a mais nova: nome e Pix ficam os da compra mais recente
            g.setVendedorNome(nome);
            if (limpar(c.getChavePix()) != null) g.setChavePix(c.getChavePix().trim());
            g.setQuantidade(g.getQuantidade() + 1);
            g.setValor(g.getValor().add(c.getValorTotal()));
            g.getCompraIds().add(c.getId());
        }
        return grupos.values().stream()
                .sorted(java.util.Comparator.comparing(PendenciaVendedor::getValor).reversed())
                .toList();
    }

    /**
     * Último preço pago por material (compras não canceladas) e, com {@code vendedor}, o último
     * pago a esse vendedor. Só materiais que já foram comprados aparecem.
     */
    @Transactional(readOnly = true)
    public List<UltimoPreco> ultimosPrecos(String vendedor) {
        Map<Long, UltimoPreco> porMaterial = new LinkedHashMap<>();
        for (MovimentacaoEstoque m : movimentacaoRepository.findItensDeCompraRecentes(null, PageRequest.of(0, 2000))) {
            porMaterial.computeIfAbsent(m.getMaterial().getId(), id -> UltimoPreco.builder()
                    .materialId(id)
                    .preco(m.getPrecoUnitario())
                    .data(FusoHorario.utcParaInstant(m.getCreatedAt()))
                    .build());
        }
        String nome = limpar(vendedor);
        if (nome != null) {
            java.util.Set<Long> vistos = new java.util.HashSet<>();
            for (MovimentacaoEstoque m : movimentacaoRepository.findItensDeCompraRecentes(
                    nome.toLowerCase(Locale.ROOT), PageRequest.of(0, 1000))) {
                Long id = m.getMaterial().getId();
                if (!vistos.add(id)) continue;
                UltimoPreco u = porMaterial.computeIfAbsent(id, k -> UltimoPreco.builder().materialId(k).build());
                u.setPrecoVendedor(m.getPrecoUnitario());
                u.setDataVendedor(FusoHorario.utcParaInstant(m.getCreatedAt()));
            }
        }
        return new ArrayList<>(porMaterial.values());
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
        return comItens(compras, authService.getAuthenticatedUsuario());
    }

    private List<CompraResponse> comItens(List<Compra> compras, Usuario usuario) {
        if (compras.isEmpty()) return List.of();
        Map<Long, List<MovimentacaoEstoque>> porCompra = movimentacaoRepository
                .findByCompraIds(compras.stream().map(Compra::getId).toList()).stream()
                .collect(Collectors.groupingBy(m -> m.getCompra().getId()));
        return compras.stream()
                .map(c -> {
                    CompraResponse r = CompraResponse.from(c, porCompra.getOrDefault(c.getId(), List.of()));
                    r.setPodeCancelar(podeCancelar(c, usuario));
                    return r;
                })
                .toList();
    }

    /** Administrador cancela qualquer compra; o operador, só as que ele registrou, no mesmo dia. */
    boolean podeCancelar(Compra compra, Usuario usuario) {
        if (usuario == null || Boolean.TRUE.equals(compra.getCancelada())) return false;
        if (usuario.getRole() == Role.ADMIN) return true;
        boolean registrouEla = compra.getUsuario() != null && compra.getUsuario().getId() != null
                && compra.getUsuario().getId().equals(usuario.getId());
        LocalDateTime registro = compra.getCreatedAt();
        return registrouEla && registro != null && fuso.paraLocal(registro).toLocalDate().equals(fuso.hoje());
    }

    /**
     * Dia escolhido → momento gravado (UTC). Hoje (ou vazio) = agora; dia anterior = meio-dia
     * daquele dia no horário de Brasília.
     */
    private LocalDateTime momentoDaCompra(LocalDate dia) {
        LocalDate hoje = fuso.hoje();
        if (dia == null || dia.equals(hoje)) return fuso.agoraUtc();
        if (dia.isAfter(hoje)) {
            throw new BusinessException("A data da compra não pode ser depois de hoje.");
        }
        if (dia.isBefore(hoje.minusDays(DIAS_RETROATIVOS))) {
            throw new BusinessException("Só dá para lançar compras de até " + DIAS_RETROATIVOS + " dias atrás.");
        }
        return fuso.inicioDoDiaUtc(dia).plusHours(12);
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
}
