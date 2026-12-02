package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.MovimentacaoRequest;
import com.sucatanet.api.application.dto.MovimentacaoResponse;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.EstoqueInsuficienteException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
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

    @Transactional
    public MovimentacaoResponse registrar(MovimentacaoRequest request) {
        // 1. Get authenticated user
        Usuario usuario = authService.getAuthenticatedUsuario();

        // 2. Lock material for atomic update
        Material material = materialRepository.findByIdComLock(request.getMaterialId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Material não encontrado com id: " + request.getMaterialId()));

        // 3. Validate active material
        if (!material.getAtivo()) {
            throw new ResourceNotFoundException("Material está desativado");
        }

        // 4. Purchase price: only purchases (ENTRADA) carry a price and change the average cost.
        //    Without an informed price, the material's reference price is used.
        BigDecimal precoUnitario = null;
        if (request.getTipo() == TipoMovimentacao.ENTRADA) {
            precoUnitario = request.getPrecoUnitario() != null
                    ? request.getPrecoUnitario()
                    : material.getPreco();
            material.aplicarCompra(request.getQuantidade(), precoUnitario);
        } else if (request.getPrecoUnitario() != null) {
            throw new BusinessException("O preço só pode ser informado em entradas (compras).");
        }

        // 5. Calculate new balance
        BigDecimal quantidadeAnterior = material.getQuantidadeAtual();
        BigDecimal quantidadePosterior;

        if (request.getTipo().aumentaEstoque()) {
            quantidadePosterior = quantidadeAnterior.add(request.getQuantidade());
        } else {
            // Validate sufficient stock for SAIDA and AJUSTE_NEGATIVO
            if (quantidadeAnterior.compareTo(request.getQuantidade()) < 0) {
                throw new EstoqueInsuficienteException(
                        String.format("Estoque insuficiente. Só tem %s %s de %s.",
                                quantidadeAnterior.stripTrailingZeros().toPlainString(),
                                material.getUnidadeMedida().getDescricao(),
                                material.getNome()));
            }
            quantidadePosterior = quantidadeAnterior.subtract(request.getQuantidade());
        }

        // 5. Create immutable movement record
        MovimentacaoEstoque movimentacao = MovimentacaoEstoque.builder()
                .material(material)
                .usuario(usuario)
                .tipo(request.getTipo())
                .quantidade(request.getQuantidade())
                .quantidadeAnterior(quantidadeAnterior)
                .quantidadePosterior(quantidadePosterior)
                .precoUnitario(precoUnitario)
                .observacao(request.getObservacao())
                .build();

        movimentacao = movimentacaoRepository.save(movimentacao);

        // 6. Update material stock
        material.setQuantidadeAtual(quantidadePosterior);
        materialRepository.save(material);

        log.info("Movimentação registrada: {} {} {} de {} (estoque: {} → {})",
                request.getTipo(),
                request.getQuantidade(),
                material.getUnidadeMedida().getDescricao(),
                material.getNome(),
                quantidadeAnterior,
                quantidadePosterior);

        return MovimentacaoResponse.fromEntity(movimentacao);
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
