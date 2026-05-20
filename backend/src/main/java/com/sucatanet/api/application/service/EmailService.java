package com.sucatanet.api.application.service;

public interface EmailService {
    void sendPasswordResetEmail(String to, String resetLink);
}
