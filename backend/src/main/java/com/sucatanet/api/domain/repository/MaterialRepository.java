package com.sucatanet.api.domain.repository;

import com.sucatanet.api.domain.model.Material;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface MaterialRepository extends JpaRepository<Material, Long> {

    List<Material> findByAtivoTrueOrderByNomeAsc();

    @Query("SELECT m FROM Material m WHERE m.ativo = true AND LOWER(m.nome) LIKE LOWER(CONCAT('%', :busca, '%')) ORDER BY m.nome")
    List<Material> buscarPorNome(String busca);

    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Material m WHERE m.id = :id")
    Optional<Material> findByIdComLock(Long id);

    @Query("SELECT m FROM Material m WHERE m.ativo = true AND m.estoqueMinimo > 0 AND m.quantidadeAtual <= m.estoqueMinimo ORDER BY m.quantidadeAtual ASC")
    List<Material> findMateriaisEmAlerta();

    @Query("SELECT COUNT(m) FROM Material m WHERE m.ativo = true")
    long countAtivos();

    @Query("SELECT COUNT(m) FROM Material m WHERE m.ativo = true AND m.estoqueMinimo > 0 AND m.quantidadeAtual <= m.estoqueMinimo")
    long countEmAlerta();

    /** Valor do estoque a custo médio (quanto foi pago pelo que está no pátio). */
    @Query("SELECT COALESCE(SUM(m.quantidadeAtual * m.custoMedio), 0) FROM Material m WHERE m.ativo = true")
    BigDecimal sumValorTotalEstoque();

    @Query("SELECT COALESCE(AVG(m.preco), 0) FROM Material m WHERE m.ativo = true")
    BigDecimal avgPrecoMateriais();
}
