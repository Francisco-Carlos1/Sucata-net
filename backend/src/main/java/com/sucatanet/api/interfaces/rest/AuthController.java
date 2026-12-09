package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.dto.*;
import com.sucatanet.api.application.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticação", description = "Login e gerenciamento de tokens")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "Autenticar usuário", description = "Retorna access token e refresh token")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar token", description = "Gera novo access token usando o refresh token")
    public ResponseEntity<LoginResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refreshToken(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Dados do usuário logado", description = "Retorna perfil do usuário autenticado")
    public ResponseEntity<UsuarioResponse> me() {
        return ResponseEntity.ok(authService.getCurrentUser());
    }

    @PostMapping("/alterar-senha")
    @Operation(summary = "Alterar minha senha", description = "Troca a senha do usuário logado e encerra as outras sessões")
    public ResponseEntity<LoginResponse> alterarSenha(@Valid @RequestBody AlterarSenhaRequest request) {
        return ResponseEntity.ok(authService.alterarSenha(request));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Solicitar recuperação de senha", description = "Gera um token seguro e envia por e-mail se o usuário existir")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.solicitarResetDeSenha(request);
        return ResponseEntity.ok(new MessageResponse("Se o e-mail informado existir em nossa base, enviaremos instruções para redefinição de senha."));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Redefinir senha", description = "Redefine a senha do usuário usando um token válido")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        try {
            authService.redefinirSenha(request);
            return ResponseEntity.ok(new MessageResponse("Senha redefinida com sucesso."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        }
    }
}
