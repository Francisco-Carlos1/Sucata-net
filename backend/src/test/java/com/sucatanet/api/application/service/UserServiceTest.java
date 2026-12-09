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

    // ─── Link de acesso para o administrador enviar ────────────

    @Test
    void usuarioSemSenhaRecebeLinkDePrimeiroAcesso() {
        Usuario novo = usuario(3L, true);
        novo.setEmail("u3@x.com");
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(novo));

        com.sucatanet.api.application.dto.LinkAcessoResponse link = service.gerarLinkAcesso(3L);

        assertThat(link.getCaminho()).isEqualTo("/login/set-password");
        assertThat(link.getValidadeHoras()).isEqualTo(48);
        assertThat(link.getToken()).hasSizeGreaterThan(60);
        verify(passwordResetTokenRepository).invalidateAllTokensForUsuario(novo);
        verify(passwordResetTokenRepository).save(any());
    }

    @Test
    void usuarioComSenhaRecebeLinkDeNovaSenhaMesmoSemEmail() {
        Usuario antigo = usuario(4L, true);
        antigo.setSenha("hash");
        when(usuarioRepository.findById(4L)).thenReturn(Optional.of(antigo));
        org.mockito.Mockito.doThrow(new RuntimeException("SMTP fora")).when(emailService)
                .sendPasswordResetEmail(any(), any());

        com.sucatanet.api.application.dto.LinkAcessoResponse link = service.gerarLinkAcesso(4L);

        assertThat(link.getCaminho()).isEqualTo("/login/reset-password");
        assertThat(link.getValidadeHoras()).isEqualTo(24);
    }

    @Test
    void usuarioDesativadoNaoRecebeLink() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(usuario(5L, false)));

        assertThatThrownBy(() -> service.gerarLinkAcesso(5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("desativado");
        verify(passwordResetTokenRepository, never()).save(any());
    }
}
