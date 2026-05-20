package com.sucatanet.api.infrastructure.email;

import com.sucatanet.api.application.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp")
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;

    @Override
    public void sendPasswordResetEmail(String to, String resetLink) {
        log.info("Enviando e-mail de redefinição de senha real para: {}", to);
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setSubject("Redefinição de Senha - SUCATA.net");
            message.setText("Olá,\n\n" +
                    "Você solicitou a redefinição de sua senha no SUCATA.net.\n" +
                    "Clique no link abaixo ou copie e cole no seu navegador para cadastrar uma nova senha:\n\n" +
                    resetLink + "\n\n" +
                    "Este link é de uso único e expira em breve.\n" +
                    "Se você não solicitou esta alteração, por favor desconsidere este e-mail.\n\n" +
                    "Atenciosamente,\n" +
                    "Equipe SUCATA.net");
            
            mailSender.send(message);
            log.info("E-mail de redefinição de senha enviado com sucesso para: {}", to);
        } catch (Exception e) {
            log.error("Falha ao enviar e-mail real para {}: {}", to, e.getMessage(), e);
            throw new RuntimeException("Erro ao enviar e-mail de redefinição de senha. Por favor, tente novamente mais tarde.");
        }
    }
}
