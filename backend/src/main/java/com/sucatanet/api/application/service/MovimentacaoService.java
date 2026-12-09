package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.MovimentacaoRequest;
import com.sucatanet.api.application.dto.MovimentacaoResponse;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.EstoqueInsuficienteException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class MovimentacaoService {

    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final MaterialRepository materialRepository;
    private final AuthService authService;

    /**
     * Saídas e ajustes avulsos. Entradas não passam por aqui: toda entrada é uma compra
     * (com vendedor e pagamento) e é registrada pela tela Compras.
     */
    @Transactional
    public MovimentacaoResponse registrar(MovimentacaoRequest request) {
        if (request.getTipo() == TipoMovimentacao.ENTRADA) {
            throw new BusinessException("Entradas são registradas pela tela Compras.");
        }
        if (request.getPrecoUnitario() != null) {
            throw new BusinessException("O preço só pode ser informado em compras.");
        }

        Usuario usuario = authService.getAuthenticatedUsuario();
        boolean ajuste = request.getTipo() == TipoMovimentacao.AJUSTE_POSITIVO
                || request.getTipo() == TipoMovimentacao.AJUSTE_NEGATIVO;
        if (ajuste && usuario.getRole() != Role.ADMIN) {
            throw new BusinessException("Só o administrador pode acertar o estoque.");
        }
        if (ajuste && (request.getObservacao() == null || request.getObservacao().trim().length() < 3)) {
            throw new BusinessException("Informe o motivo do acerto de estoque.");
        }
        Material material = buscarComLock(request.getMaterialId());
        if (!material.getAtivo()) {
            throw new ResourceNotFoundException("Material está desativado");
        }

        MovimentacaoEstoque movimentacao = movimentar(material, usuario, request.getTipo(),
                request.getQuantidade(), null, request.getObservacao(), null, false);
        return MovimentacaoResponse.fromEntity(movimentacao);
    }

    /**
     * Entrada de um item de compra: soma ao estoque e recalcula o custo médio com o preço negociado.
     * O material deve vir travado ({@link #buscarComLock}) pela transação da compra.
     */
    public MovimentacaoEstoque registrarEntradaDeCompra(Compra compra, Material material, Usuario usuario,
                                                 BigDecimal quantidade, BigDecimal precoUnitario) {
        if (!material.getAtivo()) {
            throw new BusinessException("O material " + material.getNome() + " está desativado.");
        }
        material.aplicarCompra(quantidade, precoUnitario);
        return movimentar(material, usuario, TipoMovimentacao.ENTRADA, quantidade, precoUnitario,
                observacaoDaCompra(compra), compra, false);
    }

    /**
     * Correção de um item de compra (peso e/ou preço). O histórico não é apagado: grava uma entrada
     * nova com os valores certos, um ajuste que retira a quantidade antiga e marca a entrada antiga
     * como substituída. Estoque e custo médio mudam só pela diferença.
     * Recusa se, ao diminuir o peso, o estoque atual não cobrir a diferença (material já saiu).
     */
    public MovimentacaoEstoque corrigirEntradaDeCompra(Compra compra, MovimentacaoEstoque entrada, Material material,
                                                       Usuario usuario, BigDecimal novaQuantidade,
                                                       BigDecimal novoPreco, String motivo) {
        if (!material.getAtivo()) {
            throw new BusinessException("O material " + material.getNome() + " está desativado.");
        }
        BigDecimal antigaQuantidade = entrada.getQuantidade();
        BigDecimal antigoPreco = entrada.getPrecoUnitario() != null ? entrada.getPrecoUnitario() : BigDecimal.ZERO;
        BigDecimal estoqueFinal = material.getQuantidadeAtual().add(novaQuantidade).subtract(antigaQuantidade);
        if (estoqueFinal.signum() < 0) {
            String un = material.getUnidadeMedida().getDescricao();
            throw new EstoqueInsuficienteException(String.format(
                    "Não dá para diminuir o peso de %s para %s %s: parte do %s já saiu e só restam %s %s no estoque.",
                    num(antigaQuantidade), num(novaQuantidade), un, material.getNome(),
                    num(material.getQuantidadeAtual()), un));
        }

        // Primeiro soma a entrada nova e depois retira a antiga: o estoque nunca fica negativo no meio
        material.aplicarCompra(novaQuantidade, novoPreco);
        MovimentacaoEstoque nova = movimentar(material, usuario, TipoMovimentacao.ENTRADA, novaQuantidade, novoPreco,
                observacaoDaCompra(compra), compra, true);
        material.estornarCompra(antigaQuantidade, antigoPreco);
        movimentar(material, usuario, TipoMovimentacao.AJUSTE_NEGATIVO, antigaQuantidade, null,
                observacaoDaCorrecao(compra, material, antigaQuantidade, novaQuantidade, antigoPreco, novoPreco, motivo),
                compra, true);

        entrada.setSubstituida(true);
        movimentacaoRepository.save(entrada);
        return nova;
    }

    /**
     * Cancelamento de um item de compra: retira do estoque o que entrou e desfaz o efeito no custo médio.
     * Recusa se parte do material já saiu e o estoque não cobre mais a quantidade comprada.
     */
    public MovimentacaoEstoque estornarEntradaDeCompra(Compra compra, MovimentacaoEstoque entrada, Material material,
                                                Usuario usuario) {
        BigDecimal quantidade = entrada.getQuantidade();
        if (material.getQuantidadeAtual().compareTo(quantidade) < 0) {
            throw new EstoqueInsuficienteException(String.format(
                    "Não dá para cancelar: a compra tem %s %s de %s, mas só restam %s %s no estoque.",
                    quantidade.stripTrailingZeros().toPlainString(), material.getUnidadeMedida().getDescricao(),
                    material.getNome(),
                    material.getQuantidadeAtual().stripTrailingZeros().toPlainString(),
                    material.getUnidadeMedida().getDescricao()));
        }
        material.estornarCompra(quantidade, entrada.getPrecoUnitario() != null ? entrada.getPrecoUnitario() : BigDecimal.ZERO);
        return movimentar(material, usuario, TipoMovimentacao.AJUSTE_NEGATIVO, quantidade, null,
                "Cancelamento da compra nº " + compra.getId(), compra, false);
    }

    public Material buscarComLock(Long materialId) {
        return materialRepository.findByIdComLock(materialId)
                .orElseThrow(() -> new ResourceNotFoundException("Material não encontrado com id: " + materialId));
    }

    /** Grava a movimentação (imutável) com o saldo anterior e posterior e atualiza o estoque do material. */
    private MovimentacaoEstoque movimentar(Material material, Usuario usuario, TipoMovimentacao tipo,
                                           BigDecimal quantidade, BigDecimal precoUnitario,
                                           String observacao, Compra compra, boolean correcao) {
        BigDecimal quantidadeAnterior = material.getQuantidadeAtual();
        BigDecimal quantidadePosterior;

        if (tipo.aumentaEstoque()) {
            quantidadePosterior = quantidadeAnterior.add(quantidade);
        } else {
            if (quantidadeAnterior.compareTo(quantidade) < 0) {
                throw new EstoqueInsuficienteException(
                        String.format("Estoque insuficiente. Só tem %s %s de %s.",
                                quantidadeAnterior.stripTrailingZeros().toPlainString(),
                                material.getUnidadeMedida().getDescricao(),
                                material.getNome()));
            }
            quantidadePosterior = quantidadeAnterior.subtract(quantidade);
        }

        MovimentacaoEstoque movimentacao = movimentacaoRepository.save(MovimentacaoEstoque.builder()
                .material(material)
                .usuario(usuario)
                .tipo(tipo)
                .quantidade(quantidade)
                .quantidadeAnterior(quantidadeAnterior)
                .quantidadePosterior(quantidadePosterior)
                .precoUnitario(precoUnitario)
                .observacao(observacao)
                .compra(compra)
                .correcao(correcao)
                // Entrada de compra lançada depois fica no dia da compra; o resto, na hora atual
                .createdAt(tipo == TipoMovimentacao.ENTRADA && compra != null ? compra.getDataCompra() : null)
                .build());

        material.setQuantidadeAtual(quantidadePosterior);
        materialRepository.save(material);

        log.info("Movimentação registrada: {} {} {} de {} (estoque: {} → {})",
                tipo, quantidade, material.getUnidadeMedida().getDescricao(), material.getNome(),
                quantidadeAnterior, quantidadePosterior);
        return movimentacao;
    }

    /** "Correção da compra nº 5: Cobre peso 10 → 12 kg, preço R$ 38,90 → R$ 39,00. Motivo: ..." */
    private static String observacaoDaCorrecao(Compra compra, Material material, BigDecimal qAntes, BigDecimal qDepois,
                                               BigDecimal pAntes, BigDecimal pDepois, String motivo) {
        StringBuilder sb = new StringBuilder("Correção da compra nº ").append(compra.getId()).append(": ")
                .append(material.getNome());
        String un = material.getUnidadeMedida().getDescricao();
        if (qAntes.compareTo(qDepois) != 0) {
            sb.append(" peso ").append(num(qAntes)).append(" → ").append(num(qDepois)).append(' ').append(un);
        }
        if (pAntes.compareTo(pDepois) != 0) {
            if (qAntes.compareTo(qDepois) != 0) sb.append(',');
            sb.append(" preço ").append(moeda(pAntes)).append(" → ").append(moeda(pDepois));
        }
        if (motivo != null && !motivo.isBlank()) sb.append(". Motivo: ").append(motivo.trim());
        String obs = sb.toString();
        return obs.length() > 500 ? obs.substring(0, 500) : obs;
    }

    private static String num(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String moeda(BigDecimal v) {
        return "R$ " + v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    private static String observacaoDaCompra(Compra compra) {
        String obs = "Compra nº " + compra.getId()
                + (compra.getVendedorNome() != null ? " · " + compra.getVendedorNome() : "");
        return obs.length() > 500 ? obs.substring(0, 500) : obs;
    }

    @Transactional(readOnly = true)
    public Page<MovimentacaoResponse> listar(Long materialId, TipoMovimentacao tipo,
                                              LocalDateTime dataInicio, LocalDateTime dataFim,
                                              Pageable pageable) {
        return movimentacaoRepository
                .findComFiltros(materialId, tipo, dataInicio, dataFim, pageable)
                .map(MovimentacaoResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public MovimentacaoResponse buscarPorId(Long id) {
        MovimentacaoEstoque mov = movimentacaoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movimentação não encontrada com id: " + id));
        return MovimentacaoResponse.fromEntity(mov);
    }
}
