package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.LoginResponse;
import com.sucatanet.api.application.dto.RefreshTokenRequest;
import com.sucatanet.api.application.dto.ResetPasswordRequest;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.model.PasswordResetToken;
import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.PasswordResetTokenRepository;
import com.sucatanet.api.domain.repository.UsuarioRepository;
import com.sucatanet.api.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock
    private EmailService emailService;
    @Mock
    private PasswordEncoder passwordEncoder;

    private JwtTokenProvider tokenProvider;
    private AuthService service;
    private Usuario admin;

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider(new MockEnvironment());
        ReflectionTestUtils.setField(tokenProvider, "jwtSecret", "segredo-de-teste-com-pelo-menos-32-caracteres!!");
        ReflectionTestUtils.setField(tokenProvider, "accessTokenExpirationMs", 60_000L);
        ReflectionTestUtils.setField(tokenProvider, "refreshTokenExpirationMs", 120_000L);
        tokenProvider.init();

        service = new AuthService(authenticationManager, tokenProvider, usuarioRepository,
                passwordResetTokenRepository, emailService, passwordEncoder);

        admin = Usuario.builder().id(1L).nome("Admin").login("admin").role(Role.ADMIN).tokenVersion(0L).build();
    }

    private RefreshTokenRequest refresh(String token) {
        RefreshTokenRequest r = new RefreshTokenRequest();
        r.setRefreshToken(token);
        return r;
    }

    @Test
    void refreshValidoGeraNovoAccessToken() {
        when(usuarioRepository.findByLoginAndAtivoTrue("admin")).thenReturn(Optional.of(admin));

        LoginResponse resp = service.refreshToken(refresh(tokenProvider.generateRefreshToken("admin", 0L)));

        assertThat(tokenProvider.isAccessToken(resp.getAccessToken())).isTrue();
    }

    @Test
    void refreshDeSessaoInvalidadaEhRecusado() {
        // Senha redefinida depois de emitido o refresh token: tokenVersion subiu de 0 para 1
        admin.setTokenVersion(1L);
        when(usuarioRepository.findByLoginAndAtivoTrue("admin")).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.refreshToken(refresh(tokenProvider.generateRefreshToken("admin", 0L))))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void accessTokenNaoServeComoRefresh() {
        assertThatThrownBy(() -> service.refreshToken(refresh(tokenProvider.generateAccessToken("admin", 0L))))
                .isInstanceOf(BadCredentialsException.class);
    }

    private ResetPasswordRequest reset(String token) {
        ResetPasswordRequest r = new ResetPasswordRequest();
        r.setToken(token);
        r.setNovaSenha("Ferro-Velho-Patio-2026");
        return r;
    }

    @Test
    void resetComTokenDesconhecidoDaErroDeNegocio() {
        when(passwordResetTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.redefinirSenha(reset("nao-existe")))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void resetComTokenExpiradoDaErroDeNegocioENaoTrocaSenha() {
        PasswordResetToken expirado = PasswordResetToken.builder()
                .usuario(admin).used(false).expiryDate(LocalDateTime.now().minusMinutes(1)).build();
        when(passwordResetTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(expirado));

        assertThatThrownBy(() -> service.redefinirSenha(reset("abc")))
                .isInstanceOf(BusinessException.class);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void resetValidoTrocaSenhaEInvalidaSessoes() {
        PasswordResetToken valido = PasswordResetToken.builder()
                .usuario(admin).used(false).expiryDate(LocalDateTime.now().plusMinutes(10)).build();
        when(passwordResetTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(valido));
        when(passwordEncoder.encode("Ferro-Velho-Patio-2026")).thenReturn("hash");

        service.redefinirSenha(reset("abc"));

        assertThat(admin.getSenha()).isEqualTo("hash");
        assertThat(admin.getTokenVersion()).isEqualTo(1L);
        assertThat(valido.getUsed()).isTrue();
    }
}
