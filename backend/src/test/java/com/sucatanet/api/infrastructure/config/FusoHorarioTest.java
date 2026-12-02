package com.sucatanet.api.infrastructure.config;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class FusoHorarioTest {

    private FusoHorario fusoEm(String instanteUtc) {
        return new FusoHorario(ZoneId.of("America/Sao_Paulo"), Clock.fixed(Instant.parse(instanteUtc), ZoneOffset.UTC));
    }

    @Test
    void hojeSegueOHorarioDeBrasiliaENaoODoServidor() {
        // 23:30 em Brasília do dia 01 já é dia 02 em UTC
        assertThat(fusoEm("2026-12-02T02:30:00Z").hoje()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(fusoEm("2026-12-02T03:00:00Z").hoje()).isEqualTo(LocalDate.of(2026, 12, 2));
    }

    @Test
    void inicioDoDiaEmBrasiliaCorrespondeAs3hUtc() {
        assertThat(fusoEm("2026-12-02T12:00:00Z").inicioDoDiaUtc(LocalDate.of(2026, 12, 2)))
                .isEqualTo(LocalDateTime.of(2026, 12, 2, 3, 0));
    }

    @Test
    void converteHorarioDoBancoParaBrasilia() {
        assertThat(fusoEm("2026-12-02T12:00:00Z").paraLocal(LocalDateTime.of(2026, 12, 2, 15, 35)))
                .isEqualTo(LocalDateTime.of(2026, 12, 2, 12, 35));
    }

    @Test
    void horarioDoBancoViraInstanteUtcNaApi() {
        assertThat(FusoHorario.utcParaInstant(LocalDateTime.of(2026, 12, 2, 15, 35)))
                .isEqualTo(Instant.parse("2026-12-02T15:35:00Z"));
        assertThat(FusoHorario.utcParaInstant(null)).isNull();
    }
}
