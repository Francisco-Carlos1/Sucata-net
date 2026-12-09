package com.sucatanet.api.infrastructure.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Conversões entre o horário gravado no banco (UTC) e o horário do negócio
 * (America/Sao_Paulo por padrão, configurável por APP_TIMEZONE).
 */
@Component
public class FusoHorario {

    private final ZoneId zona;
    private final Clock clock;

    @Autowired
    public FusoHorario(@Value("${app.timezone:America/Sao_Paulo}") String zona) {
        this(ZoneId.of(zona), Clock.systemUTC());
    }

    public FusoHorario(ZoneId zona, Clock clock) {
        this.zona = zona;
        this.clock = clock;
    }

    public ZoneId getZona() {
        return zona;
    }

    /** Data de hoje no fuso do negócio. */
    public LocalDate hoje() {
        return LocalDate.now(clock.withZone(zona));
    }

    /** Agora, no horário UTC usado no banco. */
    public LocalDateTime agoraUtc() {
        return LocalDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    /** Início do dia (00:00 no fuso do negócio) convertido para o horário UTC usado no banco. */
    public LocalDateTime inicioDoDiaUtc(LocalDate dia) {
        return dia.atStartOfDay(zona).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    /** Converte um horário gravado no banco (UTC) para o horário local do negócio. */
    public LocalDateTime paraLocal(LocalDateTime utc) {
        return utc == null ? null : utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zona).toLocalDateTime();
    }

    /** Horário do banco (UTC, sem fuso) como instante absoluto, para enviar na API. */
    public static Instant utcParaInstant(LocalDateTime utc) {
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
    }
}
