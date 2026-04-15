package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.Usuario;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@AllArgsConstructor
public class LoginResponse {
    private String accessToken;
    private String refreshToken;
    private UsuarioResponse usuario;
}
