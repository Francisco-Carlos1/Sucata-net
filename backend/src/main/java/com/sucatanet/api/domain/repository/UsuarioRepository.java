package com.sucatanet.api.domain.repository;

import com.sucatanet.api.domain.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByLoginAndAtivoTrue(String login);
    boolean existsByLoginIgnoreCase(String login);
    boolean existsByEmailIgnoreCase(String email);
    java.util.List<Usuario> findAllByOrderByNomeAsc();
    Optional<Usuario> findByEmailAndAtivoTrue(String email);
}
