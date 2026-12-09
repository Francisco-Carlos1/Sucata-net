package com.sucatanet.api.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Código para o usuário criar ou trocar a senha. O administrador monta o link na tela
 * (endereço do site + {@code caminho} + {@code ?token=}) e envia por WhatsApp, já que o
 * envio de e-mail pode estar desligado.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LinkAcessoResponse {
    /** "/login/set-password" (primeiro acesso) ou "/login/reset-password" (nova senha). */
    private String caminho;
    private String token;
    private int validadeHoras;
    private UsuarioResponse usuario;
}
