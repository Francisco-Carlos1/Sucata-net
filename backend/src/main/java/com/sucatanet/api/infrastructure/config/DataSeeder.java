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
                    .email("admin@sucata.net")
                    .senha(passwordEncoder.encode("Admin@2024Sucata"))
                    .role(Role.ADMIN)
                    .ativo(true)
                    .build();

            usuarioRepository.save(admin);
            log.info("Usuário admin criado com sucesso (login: admin / senha: Admin@2024Sucata / email: admin@sucata.net)");
        }

        if (!usuarioRepository.existsByLoginIgnoreCase("operador")) {
            Usuario operador = Usuario.builder()
                    .nome("Operador")
                    .login("operador")
                    .email("operador@sucata.net")
                    .senha(passwordEncoder.encode("Operador@2024Net"))
                    .role(Role.OPERADOR)
                    .ativo(true)
                    .build();

            usuarioRepository.save(operador);
            log.info("Usuário operador criado com sucesso (login: operador / senha: Operador@2024Net / email: operador@sucata.net)");
        }
    }
}
