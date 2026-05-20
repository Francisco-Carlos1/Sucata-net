package com.sucatanet.api.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import com.sucatanet.api.infrastructure.validation.ValidPassword;

@Data
public class ResetPasswordRequest {
    @NotBlank(message = "O token é obrigatório")
    private String token;

    @ValidPassword
    private String novaSenha;
}
