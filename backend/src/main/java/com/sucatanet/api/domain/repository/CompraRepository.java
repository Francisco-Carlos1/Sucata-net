package com.sucatanet.api.domain.repository;

import com.sucatanet.api.domain.model.Compra;
import com.sucatanet.api.domain.model.FormaPagamento;
import com.sucatanet.api.domain.model.StatusPagamento;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Compra c WHERE c.id = :id")
    Optional<Compra> findByIdComLock(@Param("id") Long id);

    @Query("SELECT c FROM Compra c JOIN FETCH c.usuario LEFT JOIN FETCH c.canceladaPor LEFT JOIN FETCH c.pagoPor " +
           "LEFT JOIN FETCH c.corrigidaPor WHERE c.id = :id")
    Optional<Compra> findDetalhe(@Param("id") Long id);

    /**
     * Compras com filtros opcionais, mais recentes primeiro. {@code busca} (já em minúsculas e com %)
     * procura no nome do vendedor e nos materiais; {@code numero} é o número exato da compra.
     */
    @Query("SELECT c FROM Compra c JOIN FETCH c.usuario LEFT JOIN FETCH c.canceladaPor LEFT JOIN FETCH c.pagoPor " +
           "LEFT JOIN FETCH c.corrigidaPor " +
           "WHERE c.cancelada = :canceladas " +
           "AND (:inicio IS NULL OR c.dataCompra >= :inicio) " +
           "AND (:fim IS NULL OR c.dataCompra < :fim) " +
           "AND (:forma IS NULL OR c.formaPagamento = :forma) " +
           "AND (:status IS NULL OR c.statusPagamento = :status) " +
           "AND (:materialId IS NULL OR EXISTS (SELECT 1 FROM MovimentacaoEstoque x " +
           "     WHERE x.compra = c AND x.material.id = :materialId)) " +
           "AND (:busca IS NULL OR LOWER(c.vendedorNome) LIKE :busca OR c.id = :numero " +
           "     OR EXISTS (SELECT 1 FROM MovimentacaoEstoque y WHERE y.compra = c AND LOWER(y.material.nome) LIKE :busca)) " +
           "ORDER BY c.dataCompra DESC, c.id DESC")
    List<Compra> buscar(@Param("canceladas") boolean canceladas,
                        @Param("inicio") LocalDateTime inicio,
                        @Param("fim") LocalDateTime fim,
                        @Param("forma") FormaPagamento forma,
                        @Param("status") StatusPagamento status,
                        @Param("materialId") Long materialId,
                        @Param("busca") String busca,
                        @Param("numero") Long numero,
                        Pageable pageable);

    /** Total e quantidade de compras ainda não pagas (sem as canceladas). */
    @Query("SELECT COUNT(c), COALESCE(SUM(c.valorTotal), 0) FROM Compra c " +
           "WHERE c.cancelada = false AND c.statusPagamento = com.sucatanet.api.domain.model.StatusPagamento.PENDENTE")
    List<Object[]> resumoPendentes();

    /** Compras não pagas e não canceladas, mais antigas primeiro (para agrupar por vendedor). */
    @Query("SELECT c FROM Compra c WHERE c.cancelada = false " +
           "AND c.statusPagamento = com.sucatanet.api.domain.model.StatusPagamento.PENDENTE " +
           "ORDER BY c.dataCompra ASC, c.id ASC")
    List<Compra> findPendentes();

    /** Compras recentes com vendedor informado, para sugerir nomes e chaves Pix já usados. */
    @Query("SELECT c FROM Compra c WHERE c.vendedorNome IS NOT NULL ORDER BY c.createdAt DESC, c.id DESC")
    List<Compra> findRecentesComVendedor(Pageable pageable);
}
