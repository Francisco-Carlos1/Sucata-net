package com.sucatanet.api.domain.repository;

import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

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
}
