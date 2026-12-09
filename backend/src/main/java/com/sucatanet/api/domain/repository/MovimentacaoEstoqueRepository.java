package com.sucatanet.api.domain.repository;

import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.repository.query.Param;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, Long> {

    @Query(value = "SELECT m FROM MovimentacaoEstoque m " +
            "JOIN FETCH m.material " +
            "JOIN FETCH m.usuario " +
            "WHERE (:materialId IS NULL OR m.material.id = :materialId) " +
            "AND (:tipo IS NULL OR m.tipo = :tipo) " +
            "AND (:dataInicio IS NULL OR m.createdAt >= :dataInicio) " +
            "AND (:dataFim IS NULL OR m.createdAt <= :dataFim) " +
            "ORDER BY m.createdAt DESC",
            countQuery = "SELECT COUNT(m) FROM MovimentacaoEstoque m " +
                    "WHERE (:materialId IS NULL OR m.material.id = :materialId) " +
                    "AND (:tipo IS NULL OR m.tipo = :tipo) " +
                    "AND (:dataInicio IS NULL OR m.createdAt >= :dataInicio) " +
                    "AND (:dataFim IS NULL OR m.createdAt <= :dataFim)")
    Page<MovimentacaoEstoque> findComFiltros(Long materialId, TipoMovimentacao tipo,
                                             LocalDateTime dataInicio, LocalDateTime dataFim,
                                             Pageable pageable);

    @Query("SELECT m FROM MovimentacaoEstoque m " +
            "JOIN FETCH m.material " +
            "JOIN FETCH m.usuario " +
            "ORDER BY m.createdAt DESC")
    List<MovimentacaoEstoque> findUltimas(Pageable pageable);

    boolean existsByMaterialId(Long materialId);

    List<MovimentacaoEstoque> findByCompraIdOrderByIdAsc(Long compraId);

    /** Itens (e estornos) das compras informadas, com o material carregado, em ordem de registro. */
    @Query("SELECT m FROM MovimentacaoEstoque m " +
           "JOIN FETCH m.material " +
           "WHERE m.compra.id IN :compraIds " +
           "ORDER BY m.id ASC")
    List<MovimentacaoEstoque> findByCompraIds(@Param("compraIds") List<Long> compraIds);

    /**
     * Itens de compras válidas (não canceladas), mais recentes primeiro, para achar o último preço
     * pago de cada material. {@code vendedor} (minúsculo) restringe ao nome exato do vendedor.
     */
    @Query("SELECT m FROM MovimentacaoEstoque m JOIN FETCH m.compra c " +
           "WHERE m.tipo = com.sucatanet.api.domain.model.TipoMovimentacao.ENTRADA " +
           "AND c.cancelada = false AND m.substituida = false AND m.precoUnitario IS NOT NULL " +
           "AND (:vendedor IS NULL OR LOWER(TRIM(c.vendedorNome)) = :vendedor) " +
           "ORDER BY m.createdAt DESC, m.id DESC")
    List<MovimentacaoEstoque> findItensDeCompraRecentes(@Param("vendedor") String vendedor, Pageable pageable);

    /**
     * Movimentações de um tipo no intervalo [inicio, fim) em UTC, opcionalmente de um material,
     * em ordem cronológica. Base dos relatórios de compras e saídas. Entradas de compras
     * canceladas ficam de fora.
     */
    @Query("SELECT m FROM MovimentacaoEstoque m " +
           "JOIN FETCH m.material " +
           "JOIN FETCH m.usuario " +
           "LEFT JOIN FETCH m.compra c " +
           "WHERE m.tipo = :tipo " +
           "AND (c IS NULL OR c.cancelada = false) " +
           "AND m.substituida = false " +
           "AND m.createdAt >= :inicio AND m.createdAt < :fim " +
           "AND (:materialId IS NULL OR m.material.id = :materialId) " +
           "ORDER BY m.createdAt ASC, m.id ASC")
    List<MovimentacaoEstoque> findParaRelatorio(@Param("tipo") TipoMovimentacao tipo,
                                                @Param("inicio") LocalDateTime inicio,
                                                @Param("fim") LocalDateTime fim,
                                                @Param("materialId") Long materialId);
}
