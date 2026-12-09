package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.MovimentacaoRequest;
import com.sucatanet.api.application.dto.MovimentacaoResponse;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.EstoqueInsuficienteException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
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
        Material material = buscarComLock(request.getMaterialId());
        if (!material.getAtivo()) {
            throw new ResourceNotFoundException("Material está desativado");
        }

        MovimentacaoEstoque movimentacao = movimentar(material, usuario, request.getTipo(),
                request.getQuantidade(), null, request.getObservacao(), null);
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
                observacaoDaCompra(compra), compra);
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
                "Cancelamento da compra nº " + compra.getId(), compra);
    }

    public Material buscarComLock(Long materialId) {
        return materialRepository.findByIdComLock(materialId)
                .orElseThrow(() -> new ResourceNotFoundException("Material não encontrado com id: " + materialId));
    }

    /** Grava a movimentação (imutável) com o saldo anterior e posterior e atualiza o estoque do material. */
    private MovimentacaoEstoque movimentar(Material material, Usuario usuario, TipoMovimentacao tipo,
                                           BigDecimal quantidade, BigDecimal precoUnitario,
                                           String observacao, Compra compra) {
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
