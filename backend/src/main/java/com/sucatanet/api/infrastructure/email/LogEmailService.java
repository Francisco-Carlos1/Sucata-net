package com.sucatanet.api.infrastructure.email;

import com.sucatanet.api.application.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "log", matchIfMissing = true)
public class LogEmailService implements EmailService {

    @Override
    public void sendPasswordResetEmail(String to, String resetLink) {
        log.info("==================================================================================");
        log.info("SIMULAÇÃO DE ENVIO DE E-MAIL (LOG)");
        log.info("Para: {}", to);
        log.info("Assunto: Redefinição de Senha - SUCATA.net");
        log.info("Corpo: Você solicitou a redefinição de sua senha. Clique no link abaixo para prosseguir:");
        log.info("{}", resetLink);
        log.info("==================================================================================");
    }

    @Override
    public void sendAccountActivationEmail(String to, String activationLink, String userName) {
        log.info("==================================================================================");
        log.info("SIMULAÇÃO DE ENVIO DE E-MAIL (LOG)");
        log.info("Para: {}", to);
        log.info("Assunto: Ative sua conta - SUCATA.net");
        log.info("Corpo: Olá {}, sua conta foi criada no SUCATA.net.", userName);
        log.info("Clique no link abaixo para definir sua senha e ativar sua conta:");
        log.info("{}", activationLink);
        log.info("Este link expira em 48 horas.");
        log.info("==================================================================================");
    }
}
