package com.sucatanet.api.infrastructure.validation;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class PasswordValidatorTest {

    private final PasswordValidator validator = new PasswordValidator();
    private final ConstraintValidatorContext context = mock(ConstraintValidatorContext.class, RETURNS_DEEP_STUBS);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "Curta1!", "onzeCaract1"})
    void recusaSenhasVaziasOuCurtas(String senha) {
        assertThat(validator.isValid(senha, context)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"MeuAdmin123Forte", "xxPASSWORDxxyy", "minhasenha123!!"})
    void recusaSenhasQueContemPadroesComuns(String senha) {
        assertThat(validator.isValid(senha, context)).isFalse();
    }

    @Test
    void aceitaSenhaLongaSemPadraoComum() {
        assertThat(validator.isValid("Ferro-Velho-Patio-2026", context)).isTrue();
    }

    @Test
    void senhaCurtaRegistraMensagemEspecifica() {
        assertThat(validator.isValid("abcdefghij", context)).isFalse();
        verify(context).disableDefaultConstraintViolation();
        verify(context).buildConstraintViolationWithTemplate(anyString());
    }
}
