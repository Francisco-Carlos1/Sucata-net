package com.sucatanet.api.infrastructure.security;

import com.sucatanet.api.domain.exception.TentativasExcedidasException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptServiceTest {

    /** Relógio controlável para simular a passagem do tempo. */
    static class RelogioManual extends Clock {
        private Instant agora = Instant.parse("2026-12-02T12:00:00Z");

        void avancar(Duration d) { agora = agora.plus(d); }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return agora; }
    }

    private final RelogioManual relogio = new RelogioManual();
    private final LoginAttemptService service = new LoginAttemptService(relogio);

    private void falhar(String login, int vezes) {
        for (int i = 0; i < vezes; i++) {
            service.registrarFalha(login);
        }
    }

    @Test
    void permiteTentativasAbaixoDoLimite() {
        falhar("admin", LoginAttemptService.MAX_FALHAS - 1);

        assertThatCode(() -> service.verificarBloqueio("admin")).doesNotThrowAnyException();
    }

    @Test
    void bloqueiaAoAtingirOLimite() {
        falhar("admin", LoginAttemptService.MAX_FALHAS);

        assertThatThrownBy(() -> service.verificarBloqueio("admin"))
                .isInstanceOf(TentativasExcedidasException.class)
                .hasMessageContaining("minuto");
    }

    @Test
    void bloqueioIgnoraMaiusculasEEspacos() {
        falhar(" ADMIN ", LoginAttemptService.MAX_FALHAS);

        assertThatThrownBy(() -> service.verificarBloqueio("admin"))
                .isInstanceOf(TentativasExcedidasException.class);
    }

    @Test
    void bloqueioDeUmLoginNaoAfetaOutro() {
        falhar("admin", LoginAttemptService.MAX_FALHAS);

        assertThatCode(() -> service.verificarBloqueio("operador")).doesNotThrowAnyException();
    }

    @Test
    void bloqueioExpiraDepoisDaJanela() {
        falhar("admin", LoginAttemptService.MAX_FALHAS);
        relogio.avancar(LoginAttemptService.JANELA.plusSeconds(1));

        assertThatCode(() -> service.verificarBloqueio("admin")).doesNotThrowAnyException();
    }

    @Test
    void loginComSucessoZeraAsFalhas() {
        falhar("admin", LoginAttemptService.MAX_FALHAS - 1);
        service.registrarSucesso("admin");
        falhar("admin", LoginAttemptService.MAX_FALHAS - 1);

        assertThatCode(() -> service.verificarBloqueio("admin")).doesNotThrowAnyException();
    }
}
