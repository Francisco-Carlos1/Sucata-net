package com.sucatanet.api.infrastructure.config;

import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (!usuarioRepository.existsByLoginIgnoreCase("admin")) {
            Usuario admin = Usuario.builder()
                    .nome("Administrador")
                    .login("admin")
                    .senha(passwordEncoder.encode("admin123"))
                    .role(Role.ADMIN)
                    .ativo(true)
                    .build();

            usuarioRepository.save(admin);
            log.info("Usuário admin criado com sucesso (login: admin / senha: admin123)");
        }

        if (!usuarioRepository.existsByLoginIgnoreCase("operador")) {
            Usuario operador = Usuario.builder()
                    .nome("Operador")
                    .login("operador")
                    .senha(passwordEncoder.encode("oper123"))
                    .role(Role.OPERADOR)
                    .ativo(true)
                    .build();

            usuarioRepository.save(operador);
            log.info("Usuário operador criado com sucesso (login: operador / senha: oper123)");
        }
    }
}
