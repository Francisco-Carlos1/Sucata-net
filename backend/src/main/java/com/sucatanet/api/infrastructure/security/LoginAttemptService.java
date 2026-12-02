package com.sucatanet.api.infrastructure.security;

import com.sucatanet.api.domain.exception.TentativasExcedidasException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Proteção contra força bruta no login: após {@value #MAX_FALHAS} senhas erradas para o mesmo
 * login dentro da janela, novas tentativas ficam bloqueadas até a janela expirar.
 * O controle é em memória, adequado para uma única instância do backend.
 */
@Slf4j
@Component
public class LoginAttemptService {

    static final int MAX_FALHAS = 5;
    static final Duration JANELA = Duration.ofMinutes(15);
    private static final int LIMPEZA_ACIMA_DE = 1_000;

    private final Clock clock;
    private final Map<String, Registro> falhas = new ConcurrentHashMap<>();

    private record Registro(int quantidade, Instant inicio) {}

    @Autowired
    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public void verificarBloqueio(String login) {
        Registro r = falhas.get(chave(login));
        if (r == null) {
            return;
        }
        if (expirou(r)) {
            falhas.remove(chave(login));
            return;
        }
        if (r.quantidade() >= MAX_FALHAS) {
            long minutos = Math.max(1, Duration.between(clock.instant(), r.inicio().plus(JANELA)).toMinutes() + 1);
            throw new TentativasExcedidasException(
                    "Muitas tentativas de login sem sucesso. Tente novamente em " + minutos + " minuto(s).");
        }
    }

    public void registrarFalha(String login) {
        if (falhas.size() > LIMPEZA_ACIMA_DE) {
            falhas.values().removeIf(this::expirou);
        }
        Registro atualizado = falhas.compute(chave(login), (k, r) ->
                r == null || expirou(r) ? new Registro(1, clock.instant()) : new Registro(r.quantidade() + 1, r.inicio()));
        if (atualizado.quantidade() == MAX_FALHAS) {
            log.warn("Login '{}' bloqueado temporariamente após {} tentativas sem sucesso", chave(login), MAX_FALHAS);
        }
    }

    public void registrarSucesso(String login) {
        falhas.remove(chave(login));
    }

    private boolean expirou(Registro r) {
        return clock.instant().isAfter(r.inicio().plus(JANELA));
    }

    private static String chave(String login) {
        return login == null ? "" : login.trim().toLowerCase(Locale.ROOT);
    }
}
