package com.sucatanet.api.infrastructure.config;

import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Cria os usuários iniciais (admin e operador) quando ainda não existem.
 * As senhas podem ser definidas por SEED_ADMIN_PASSWORD e SEED_OPERADOR_PASSWORD;
 * sem elas, valem as senhas de desenvolvimento documentadas no README.
 * Usuários já existentes nunca são alterados.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.admin-password:Admin@2024Sucata}")
    private String adminPassword;

    @Value("${app.seed.operador-password:Operador@2024Net}")
    private String operadorPassword;

    @Override
    public void run(String... args) {
        criarSeNaoExistir("Administrador", "admin", "admin@sucata.net", adminPassword, Role.ADMIN);
        criarSeNaoExistir("Operador", "operador", "operador@sucata.net", operadorPassword, Role.OPERADOR);
    }

    private void criarSeNaoExistir(String nome, String login, String email, String senha, Role role) {
        if (usuarioRepository.existsByLoginIgnoreCase(login)) {
            return;
        }
        if (senha == null || senha.isBlank()) {
            // Variável definida mas vazia: nunca criar usuário com senha em branco
            log.error("Senha inicial de '{}' está vazia; usuário não foi criado.", login);
            return;
        }

        Usuario usuario = Usuario.builder()
                .nome(nome)
                .login(login)
                .email(email)
                .senha(passwordEncoder.encode(senha))
                .role(role)
                .ativo(true)
                .build();

        usuarioRepository.save(usuario);
        log.info("Usuário inicial '{}' ({}) criado. Troque a senha padrão após o primeiro acesso.", login, role);
    }
}
