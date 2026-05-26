package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.Usuario;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
public class UsuarioResponse {
    private Long id;
    private String nome;
    private String login;
    private String email;
    private Role role;
    private Boolean ativo;
    private Boolean pendente;
    private LocalDateTime createdAt;

    public static UsuarioResponse fromEntity(Usuario usuario) {
        return UsuarioResponse.builder()
                .id(usuario.getId())
                .nome(usuario.getNome())
                .login(usuario.getLogin())
                .email(usuario.getEmail())
                .role(usuario.getRole())
                .ativo(usuario.getAtivo())
                .pendente(usuario.getSenha() == null)
                .createdAt(usuario.getCreatedAt())
                .build();
    }
}
