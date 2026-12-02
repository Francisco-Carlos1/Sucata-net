package com.sucatanet.api.application.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CancelamentoRequest {
    @Size(max = 255, message = "Motivo deve ter no máximo 255 caracteres")
    private String motivo;
}
