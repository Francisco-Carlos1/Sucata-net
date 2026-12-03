package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.StatusColeta;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ColetaStatusRequest {
    @NotNull(message = "Situação é obrigatória")
    private StatusColeta status;
}
