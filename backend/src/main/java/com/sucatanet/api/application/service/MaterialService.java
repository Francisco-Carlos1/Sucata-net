package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.MaterialRequest;
import com.sucatanet.api.application.dto.MaterialResponse;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.MaterialDuplicadoException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialService {

    private final MaterialRepository materialRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;

    @Transactional(readOnly = true)
    public List<MaterialResponse> listar(String busca) {
        List<Material> materiais;

        if (busca != null && !busca.isBlank()) {
            materiais = materialRepository.buscarPorNome(busca.trim());
        } else {
            materiais = materialRepository.findByAtivoTrueOrderByNomeAsc();
        }

        return materiais.stream()
                .map(MaterialResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MaterialResponse buscarPorId(Long id) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Material não encontrado com id: " + id));

        return MaterialResponse.fromEntity(material);
    }

    @Transactional
    public MaterialResponse criar(MaterialRequest request) {
        if (materialRepository.existsByNomeIgnoreCase(request.getNome().trim())) {
            throw new MaterialDuplicadoException(
                    "Já existe um material chamado '" + request.getNome().trim() + "'");
        }

        Material material = Material.builder()
                .nome(request.getNome().trim())
                .unidadeMedida(request.getUnidadeMedida())
                .estoqueMinimo(request.getEstoqueMinimo())
                .preco(request.getPreco())
                .build();

        material = materialRepository.save(material);
        log.info("Material criado: {} (id: {})", material.getNome(), material.getId());

        return MaterialResponse.fromEntity(material);
    }

    @Transactional
    public MaterialResponse atualizar(Long id, MaterialRequest request) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Material não encontrado com id: " + id));

        if (materialRepository.existsByNomeIgnoreCaseAndIdNot(request.getNome().trim(), id)) {
            throw new MaterialDuplicadoException(
                    "Já existe outro material chamado '" + request.getNome().trim() + "'");
        }

        material.setNome(request.getNome().trim());
        material.setUnidadeMedida(request.getUnidadeMedida());
        material.setEstoqueMinimo(request.getEstoqueMinimo());
        material.setPreco(request.getPreco());

        material = materialRepository.save(material);
        log.info("Material atualizado: {} (id: {})", material.getNome(), material.getId());

        return MaterialResponse.fromEntity(material);
    }

    @Transactional
    public void desativar(Long id) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Material não encontrado com id: " + id));

        if (movimentacaoRepository.existsByMaterialId(id)) {
            material.setAtivo(false);
            materialRepository.save(material);
            log.info("Material desativado (possui movimentações): {} (id: {})",
                    material.getNome(), material.getId());
        } else {
            materialRepository.delete(material);
            log.info("Material excluído (sem movimentações): {} (id: {})",
                    material.getNome(), material.getId());
        }
    }
}
