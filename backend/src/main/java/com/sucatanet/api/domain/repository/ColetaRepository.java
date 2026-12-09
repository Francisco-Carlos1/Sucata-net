package com.sucatanet.api.domain.repository;

import com.sucatanet.api.domain.model.Coleta;
import com.sucatanet.api.domain.model.StatusColeta;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ColetaRepository extends JpaRepository<Coleta, Long> {

    @Query("SELECT c FROM Coleta c JOIN FETCH c.usuario WHERE c.id = :id")
    Optional<Coleta> findDetalhe(@Param("id") Long id);

    /**
     * Coletas com filtros opcionais. As que ainda estão a fazer vêm primeiro (mais antigas antes,
     * na ordem em que foram pedidas); as feitas, depois, das mais recentes para as mais antigas.
     * {@code busca} (já em minúsculas e com %) procura no nome, rua, bairro e telefone.
     */
    @Query("SELECT c FROM Coleta c JOIN FETCH c.usuario " +
           "WHERE (:status IS NULL OR c.status = :status) " +
           "AND (:busca IS NULL OR LOWER(c.nome) LIKE :busca OR LOWER(c.rua) LIKE :busca " +
           "     OR LOWER(c.bairro) LIKE :busca OR c.telefone LIKE :busca) " +
           "ORDER BY CASE WHEN c.status = com.sucatanet.api.domain.model.StatusColeta.PENDENTE THEN 0 ELSE 1 END, " +
           "CASE WHEN c.status = com.sucatanet.api.domain.model.StatusColeta.PENDENTE THEN c.createdAt END ASC, " +
           "CASE WHEN c.status = com.sucatanet.api.domain.model.StatusColeta.PENDENTE THEN c.id END ASC, " +
           "c.realizadaEm DESC, c.id DESC")
    List<Coleta> buscar(@Param("status") StatusColeta status,
                        @Param("busca") String busca,
                        Pageable pageable);

    long countByStatus(StatusColeta status);
}
