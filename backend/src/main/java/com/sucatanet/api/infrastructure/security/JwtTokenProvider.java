package com.sucatanet.api.infrastructure.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Date;

@Slf4j
@Component
public class JwtTokenProvider {

    static final String TYPE_ACCESS = "access";
    static final String TYPE_REFRESH = "refresh";

    /** Segredo de desenvolvimento publicado no repositório: nunca pode ser usado em produção. */
    static final String DEFAULT_DEV_SECRET = "sucatanet-mvp-secret-key-change-in-production-minimum-32-chars";

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.access-token-expiration-ms}")
    private long accessTokenExpirationMs;

    @Value("${app.jwt.refresh-token-expiration-ms}")
    private long refreshTokenExpirationMs;

    private final Environment environment;

    private SecretKey key;

    public JwtTokenProvider(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void init() {
        boolean prod = Arrays.asList(environment.getActiveProfiles()).contains("prod");
        if (DEFAULT_DEV_SECRET.equals(jwtSecret)) {
            if (prod) {
                throw new IllegalStateException(
                        "JWT_SECRET não configurado: o segredo padrão de desenvolvimento não pode ser usado em produção.");
            }
            log.warn("Usando o JWT_SECRET padrão de desenvolvimento. Defina JWT_SECRET fora do ambiente local.");
        }
        this.key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(String username, Long tokenVersion) {
        return generateToken(username, tokenVersion, accessTokenExpirationMs, TYPE_ACCESS);
    }

    public String generateRefreshToken(String username, Long tokenVersion) {
        return generateToken(username, tokenVersion, refreshTokenExpirationMs, TYPE_REFRESH);
    }

    private String generateToken(String username, Long tokenVersion, long expirationMs, String type) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(username)
                .claim("type", type)
                .claim("tv", tokenVersion != null ? tokenVersion : 0L)
                .issuedAt(now)
                .expiration(expiration)
                .signWith(key)
                .compact();
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String getUsernameFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    public Long getTokenVersionFromToken(String token) {
        try {
            Long tv = parseClaims(token).get("tv", Long.class);
            return tv != null ? tv : 0L;
        } catch (JwtException | IllegalArgumentException e) {
            return 0L;
        }
    }

    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Token JWT inválido: {}", e.getMessage());
            return false;
        }
    }

    public boolean isAccessToken(String token) {
        return hasType(token, TYPE_ACCESS);
    }

    public boolean isRefreshToken(String token) {
        return hasType(token, TYPE_REFRESH);
    }

    private boolean hasType(String token, String expected) {
        try {
            return expected.equals(parseClaims(token).get("type", String.class));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}
