package com.sucatanet.api.infrastructure.email;

import com.sucatanet.api.application.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Sem servidor de e-mail: só registra no log que o e-mail seria enviado. O link (que dá acesso à
 * conta) só aparece no log com {@code app.email.log-links=true}, para uso no computador de
 * desenvolvimento. Em produção o administrador copia o link na tela Usuários.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "log", matchIfMissing = true)
public class LogEmailService implements EmailService {

    private final boolean mostrarLinks;

    public LogEmailService(@Value("${app.email.log-links:false}") boolean mostrarLinks) {
        this.mostrarLinks = mostrarLinks;
    }

    @Override
    public void sendPasswordResetEmail(String to, String resetLink) {
        log.info("E-mail não enviado (envio desligado): redefinição de senha para {}. {}", to, link(resetLink));
    }

    @Override
    public void sendAccountActivationEmail(String to, String activationLink, String userName) {
        log.info("E-mail não enviado (envio desligado): ativação da conta de {} ({}). {}", userName, to, link(activationLink));
    }

    private String link(String link) {
        return mostrarLinks ? "Link: " + link : "O administrador pode gerar o link na tela Usuários.";
    }
}
