package com.sucatanet.api.application.dto;

import com.sucatanet.api.domain.model.Coleta;
import com.sucatanet.api.domain.model.StatusColeta;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ColetaResponse {
    private Long id;
    private String nome;
    private String rua;
    private String numero;
    private String bairro;
    private String telefone;
    private String observacao;
    private StatusColeta status;
    private Instant realizadaEm;
    private String usuarioNome;
    private Instant createdAt;

    public static ColetaResponse from(Coleta c) {
        return ColetaResponse.builder()
                .id(c.getId())
                .nome(c.getNome())
                .rua(c.getRua())
                .numero(c.getNumero())
                .bairro(c.getBairro())
                .telefone(c.getTelefone())
                .observacao(c.getObservacao())
                .status(c.getStatus())
                .realizadaEm(FusoHorario.utcParaInstant(c.getRealizadaEm()))
                .usuarioNome(c.getUsuario() != null ? c.getUsuario().getNome() : null)
                .createdAt(FusoHorario.utcParaInstant(c.getCreatedAt()))
                .build();
    }
}
