package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.CreateUserRequest;
import com.sucatanet.api.application.dto.UsuarioResponse;
import com.sucatanet.api.domain.model.PasswordResetToken;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.PasswordResetTokenRepository;
import com.sucatanet.api.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailService emailService;

    @Value("${app.frontend.url:http://localhost:4200}")
    private String frontendUrl;

    @Transactional
    public UsuarioResponse criarUsuario(CreateUserRequest request) {
        // Validate unique login
        if (usuarioRepository.existsByLoginIgnoreCase(request.getLogin())) {
            throw new IllegalArgumentException("Já existe um usuário com este login.");
        }

        // Validate unique email
        if (usuarioRepository.existsByEmailIgnoreCase(request.getEmail())) {
            throw new IllegalArgumentException("Já existe um usuário com este e-mail.");
        }

        // Create user without password (pending activation)
        Usuario usuario = Usuario.builder()
                .nome(request.getNome())
                .login(request.getLogin().toLowerCase().trim())
                .email(request.getEmail().toLowerCase().trim())
                .role(request.getRole())
                .ativo(true)
                .build();
        // senha is null - user must activate account

        usuarioRepository.save(usuario);

        // Generate and send activation token
        enviarTokenAtivacao(usuario);

        log.info("Usuário criado com sucesso: {} (login: {}, role: {})", usuario.getNome(), usuario.getLogin(), usuario.getRole());

        return UsuarioResponse.fromEntity(usuario);
    }

    public List<UsuarioResponse> listarUsuarios() {
        return usuarioRepository.findAllByOrderByNomeAsc().stream()
                .map(UsuarioResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional
    public UsuarioResponse toggleAtivoUsuario(Long id, Long usuarioLogadoId) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));

        // Impede que o admin se tranque fora do sistema desativando a própria conta
        if (usuario.getAtivo() && usuario.getId().equals(usuarioLogadoId)) {
            throw new IllegalArgumentException("Você não pode desativar a sua própria conta.");
        }

        usuario.setAtivo(!usuario.getAtivo());
        
        // If deactivating, increment token version to invalidate all sessions
        if (!usuario.getAtivo()) {
            usuario.setTokenVersion(usuario.getTokenVersion() + 1);
        }

        usuarioRepository.save(usuario);
        log.info("Usuário {} {}: {}", usuario.getAtivo() ? "ativado" : "desativado", usuario.getLogin(), usuario.getNome());

        return UsuarioResponse.fromEntity(usuario);
    }

    @Transactional
    public void reenviarAtivacao(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));

        if (usuario.getSenha() != null) {
            throw new IllegalArgumentException("Este usuário já ativou sua conta.");
        }

        if (!usuario.getAtivo()) {
            throw new IllegalArgumentException("Este usuário está desativado.");
        }

        enviarTokenAtivacao(usuario);
        log.info("Link de ativação reenviado para: {} ({})", usuario.getNome(), usuario.getEmail());
    }

    private void enviarTokenAtivacao(Usuario usuario) {
        // Invalidate all existing tokens for this user
        passwordResetTokenRepository.invalidateAllTokensForUsuario(usuario);

        // Generate token (same mechanism as password reset)
        String token = UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString();
        String tokenHash = hashToken(token);

        PasswordResetToken activationToken = PasswordResetToken.builder()
                .tokenHash(tokenHash)
                .usuario(usuario)
                .expiryDate(LocalDateTime.now().plusHours(48)) // 48 hours for activation
                .build();

        passwordResetTokenRepository.save(activationToken);

        // Send activation email
        String activationLink = frontendUrl + "/login/set-password?token=" + token;
        emailService.sendAccountActivationEmail(usuario.getEmail(), activationLink, usuario.getNome());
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
