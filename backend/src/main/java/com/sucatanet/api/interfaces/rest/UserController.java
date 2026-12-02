package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.dto.CreateUserRequest;
import com.sucatanet.api.application.dto.MessageResponse;
import com.sucatanet.api.application.dto.UsuarioResponse;
import com.sucatanet.api.application.service.UserService;
import com.sucatanet.api.infrastructure.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@Tag(name = "Usuários", description = "Gerenciamento de usuários (ADMIN)")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    @PostMapping
    @Operation(summary = "Criar usuário", description = "Cria um novo usuário e envia link de ativação por e-mail")
    public ResponseEntity<?> criar(@Valid @RequestBody CreateUserRequest request) {
        try {
            UsuarioResponse usuario = userService.criarUsuario(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(usuario);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        }
    }

    @GetMapping
    @Operation(summary = "Listar usuários", description = "Retorna todos os usuários do sistema")
    public ResponseEntity<List<UsuarioResponse>> listar() {
        return ResponseEntity.ok(userService.listarUsuarios());
    }

    @PatchMapping("/{id}/toggle-ativo")
    @Operation(summary = "Ativar/desativar usuário", description = "Alterna o status ativo/inativo do usuário")
    public ResponseEntity<?> toggleAtivo(@PathVariable Long id,
                                         @AuthenticationPrincipal CustomUserDetails usuarioLogado) {
        try {
            return ResponseEntity.ok(userService.toggleAtivoUsuario(id, usuarioLogado.getId()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        }
    }

    @PostMapping("/{id}/reenviar-ativacao")
    @Operation(summary = "Reenviar ativação", description = "Reenvia o link de ativação por e-mail")
    public ResponseEntity<?> reenviarAtivacao(@PathVariable Long id) {
        try {
            userService.reenviarAtivacao(id);
            return ResponseEntity.ok(new MessageResponse("Link de ativação reenviado com sucesso."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        }
    }
}
