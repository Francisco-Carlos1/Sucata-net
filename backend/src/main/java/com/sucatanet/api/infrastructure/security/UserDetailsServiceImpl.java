package com.sucatanet.api.infrastructure.security;

import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByLoginAndAtivoTrue(login)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado: " + login));

        if (usuario.getSenha() == null) {
            throw new UsernameNotFoundException("Conta ainda não ativada. Verifique seu e-mail para definir sua senha.");
        }

        return CustomUserDetails.fromUsuario(usuario);
    }
}
