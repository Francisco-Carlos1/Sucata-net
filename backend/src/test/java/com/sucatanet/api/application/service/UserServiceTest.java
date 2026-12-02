package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.UsuarioResponse;
import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.PasswordResetTokenRepository;
import com.sucatanet.api.domain.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock
    private EmailService emailService;

    @InjectMocks
    private UserService service;

    private Usuario usuario(Long id, boolean ativo) {
        return Usuario.builder().id(id).nome("U" + id).login("u" + id).role(Role.ADMIN)
                .ativo(ativo).tokenVersion(0L).build();
    }

    @Test
    void adminNaoPodeDesativarAPropriaConta() {
        Usuario eu = usuario(1L, true);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(eu));

        assertThatThrownBy(() -> service.toggleAtivoUsuario(1L, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("própria conta");
        assertThat(eu.getAtivo()).isTrue();
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void desativarOutroUsuarioInvalidaAsSessoesDele() {
        Usuario outro = usuario(2L, true);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(outro));

        UsuarioResponse resp = service.toggleAtivoUsuario(2L, 1L);

        assertThat(outro.getAtivo()).isFalse();
        assertThat(outro.getTokenVersion()).isEqualTo(1L);
        assertThat(resp).isNotNull();
        verify(usuarioRepository).save(outro);
    }

    @Test
    void reativarOutroUsuarioFunciona() {
        Usuario outro = usuario(2L, false);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(outro));

        service.toggleAtivoUsuario(2L, 1L);

        assertThat(outro.getAtivo()).isTrue();
    }
}
