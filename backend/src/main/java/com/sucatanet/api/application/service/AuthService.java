package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.*;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.model.PasswordResetToken;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.PasswordResetTokenRepository;
import com.sucatanet.api.domain.repository.UsuarioRepository;
import com.sucatanet.api.infrastructure.security.CustomUserDetails;
import com.sucatanet.api.infrastructure.security.JwtTokenProvider;
import com.sucatanet.api.infrastructure.security.LoginAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UsuarioRepository usuarioRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttemptService;

    @Value("${app.frontend.url:http://localhost:4200}")
    private String frontendUrl;

    public LoginResponse login(LoginRequest request) {
        loginAttemptService.verificarBloqueio(request.getLogin());
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getLogin(), request.getSenha()));

            CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();

            String accessToken = jwtTokenProvider.generateAccessToken(userDetails.getUsername(), userDetails.getTokenVersion());
            String refreshToken = jwtTokenProvider.generateRefreshToken(userDetails.getUsername(), userDetails.getTokenVersion());

            Usuario usuario = usuarioRepository.findByLoginAndAtivoTrue(userDetails.getUsername())
                    .orElseThrow(() -> new BadCredentialsException("Usuário não encontrado"));

            loginAttemptService.registrarSucesso(request.getLogin());

            return LoginResponse.builder()
                    .accessToken(accessToken)
                    .refreshToken(refreshToken)
                    .usuario(UsuarioResponse.fromEntity(usuario))
                    .build();

        } catch (BadCredentialsException e) {
            loginAttemptService.registrarFalha(request.getLogin());
            throw new BadCredentialsException("Login ou senha inválidos");
        }
    }

    /**
     * Troca a senha do usuário logado. As outras sessões (outros aparelhos) são encerradas;
     * este aparelho recebe tokens novos e continua conectado.
     */
    @Transactional
    public LoginResponse alterarSenha(AlterarSenhaRequest request) {
        Usuario usuario = getAuthenticatedUsuario();
        if (usuario.getSenha() == null || !passwordEncoder.matches(request.getSenhaAtual(), usuario.getSenha())) {
            throw new BusinessException("A senha atual está incorreta.");
        }
        if (passwordEncoder.matches(request.getNovaSenha(), usuario.getSenha())) {
            throw new BusinessException("A nova senha precisa ser diferente da atual.");
        }
        usuario.setSenha(passwordEncoder.encode(request.getNovaSenha()));
        long versao = (usuario.getTokenVersion() != null ? usuario.getTokenVersion() : 0L) + 1;
        usuario.setTokenVersion(versao);
        usuarioRepository.save(usuario);
        return LoginResponse.builder()
                .accessToken(jwtTokenProvider.generateAccessToken(usuario.getLogin(), versao))
                .refreshToken(jwtTokenProvider.generateRefreshToken(usuario.getLogin(), versao))
                .usuario(UsuarioResponse.fromEntity(usuario))
                .build();
    }

    public LoginResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();

        if (!jwtTokenProvider.validateToken(refreshToken) || !jwtTokenProvider.isRefreshToken(refreshToken)) {
            throw new BadCredentialsException("Refresh token inválido ou expirado");
        }

        String username = jwtTokenProvider.getUsernameFromToken(refreshToken);
        
        Usuario usuario = usuarioRepository.findByLoginAndAtivoTrue(username)
                .orElseThrow(() -> new BadCredentialsException("Usuário não encontrado"));

        // Sessões invalidadas (ex.: após redefinir a senha) não podem gerar novos access tokens
        Long tokenVersion = usuario.getTokenVersion() != null ? usuario.getTokenVersion() : 0L;
        if (!tokenVersion.equals(jwtTokenProvider.getTokenVersionFromToken(refreshToken))) {
            throw new BadCredentialsException("Sessão expirada. Faça login novamente.");
        }

        String newAccessToken = jwtTokenProvider.generateAccessToken(username, usuario.getTokenVersion());

        return LoginResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(refreshToken)
                .usuario(UsuarioResponse.fromEntity(usuario))
                .build();
    }

    public UsuarioResponse getCurrentUser() {
        CustomUserDetails userDetails = (CustomUserDetails) SecurityContextHolder
                .getContext().getAuthentication().getPrincipal();

        Usuario usuario = usuarioRepository.findByLoginAndAtivoTrue(userDetails.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Usuário não encontrado"));

        return UsuarioResponse.fromEntity(usuario);
    }

    public Usuario getAuthenticatedUsuario() {
        CustomUserDetails userDetails = (CustomUserDetails) SecurityContextHolder
                .getContext().getAuthentication().getPrincipal();

        return usuarioRepository.findByLoginAndAtivoTrue(userDetails.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Usuário não encontrado"));
    }

    // Armazena o e-mail e a última vez que solicitou reset
    private final Map<String, LocalDateTime> resetAttempts = new ConcurrentHashMap<>();

    @Transactional
    public void solicitarResetDeSenha(ForgotPasswordRequest request) {
        String email = request.getEmail();
        
        // Rate limit básico: 1 requisição por minuto por email
        LocalDateTime lastAttempt = resetAttempts.get(email);
        if (lastAttempt != null && ChronoUnit.MINUTES.between(lastAttempt, LocalDateTime.now()) < 1) {
            return; // Silenciosamente falha para não revelar a política/existência ou joga erro amigável se quiser.
        }
        if (resetAttempts.size() > 1_000) {
            // Evita crescimento indefinido do mapa: descarta registros com mais de 1 minuto
            LocalDateTime limite = LocalDateTime.now().minusMinutes(1);
            resetAttempts.values().removeIf(t -> t.isBefore(limite));
        }
        resetAttempts.put(email, LocalDateTime.now());

        Optional<Usuario> usuarioOpt = usuarioRepository.findByLoginAndAtivoTrue(email);
        if (usuarioOpt.isEmpty()) {
            usuarioOpt = usuarioRepository.findByEmailAndAtivoTrue(email);
        }

        if (usuarioOpt.isEmpty()) {
            return;
        }

        Usuario usuario = usuarioOpt.get();

        passwordResetTokenRepository.invalidateAllTokensForUsuario(usuario);

        String token = UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString();
        String tokenHash = hashToken(token);

        PasswordResetToken resetToken = PasswordResetToken.builder()
                .tokenHash(tokenHash)
                .usuario(usuario)
                .expiryDate(LocalDateTime.now().plusMinutes(15))
                .build();

        passwordResetTokenRepository.save(resetToken);

        String resetLink = frontendUrl + "/login/reset-password?token=" + token;
        String emailTo = usuario.getEmail() != null ? usuario.getEmail() : usuario.getLogin();
        emailService.sendPasswordResetEmail(emailTo, resetLink);
    }

    @Transactional
    public void redefinirSenha(ResetPasswordRequest request) {
        String tokenHash = hashToken(request.getToken());

        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException("Link de redefinição inválido ou expirado. Solicite um novo."));

        if (resetToken.getUsed() || resetToken.getExpiryDate().isBefore(LocalDateTime.now())) {
            throw new BusinessException("Link de redefinição inválido ou expirado. Solicite um novo.");
        }

        Usuario usuario = resetToken.getUsuario();
        usuario.setSenha(passwordEncoder.encode(request.getNovaSenha()));
        usuario.setTokenVersion(usuario.getTokenVersion() + 1);

        resetToken.setUsed(true);

        usuarioRepository.save(usuario);
        passwordResetTokenRepository.save(resetToken);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Erro ao processar token de segurança", e);
        }
    }
}
