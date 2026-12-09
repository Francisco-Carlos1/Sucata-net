package com.sucatanet.api.application.dto;

import com.sucatanet.api.infrastructure.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AlterarSenhaRequest {
    @NotBlank(message = "Informe a senha atual")
    private String senhaAtual;

    @ValidPassword
    private String novaSenha;
}
