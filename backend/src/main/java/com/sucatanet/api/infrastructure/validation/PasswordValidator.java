package com.sucatanet.api.infrastructure.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Arrays;
import java.util.List;

public class PasswordValidator implements ConstraintValidator<ValidPassword, String> {

    private static final int MIN_LENGTH = 12;
    private static final List<String> COMMON_PASSWORDS = Arrays.asList(
            "123456", "12345678", "123456789", "senha123", "admin123", "qwerty", "password"
    );

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (password == null || password.trim().isEmpty()) {
            return false;
        }

        if (password.length() < MIN_LENGTH) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("A senha deve ter no mínimo " + MIN_LENGTH + " caracteres.")
                    .addConstraintViolation();
            return false;
        }

        String lowerCasePassword = password.toLowerCase();
        for (String common : COMMON_PASSWORDS) {
            if (lowerCasePassword.contains(common)) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate("A senha informada é muito comum ou fraca. Tente uma mais segura.")
                        .addConstraintViolation();
                return false;
            }
        }

        return true;
    }
}
