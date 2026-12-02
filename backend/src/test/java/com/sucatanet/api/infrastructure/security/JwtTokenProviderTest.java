package com.sucatanet.api.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = "segredo-de-teste-com-pelo-menos-32-caracteres!!";

    static JwtTokenProvider provider(String secret, String... profiles) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(profiles);
        JwtTokenProvider p = new JwtTokenProvider(env);
        ReflectionTestUtils.setField(p, "jwtSecret", secret);
        ReflectionTestUtils.setField(p, "accessTokenExpirationMs", 60_000L);
        ReflectionTestUtils.setField(p, "refreshTokenExpirationMs", 120_000L);
        p.init();
        return p;
    }

    @Test
    void accessTokenTemTipoUsuarioEVersao() {
        JwtTokenProvider p = provider(SECRET);
        String token = p.generateAccessToken("admin", 3L);

        assertThat(p.validateToken(token)).isTrue();
        assertThat(p.isAccessToken(token)).isTrue();
        assertThat(p.isRefreshToken(token)).isFalse();
        assertThat(p.getUsernameFromToken(token)).isEqualTo("admin");
        assertThat(p.getTokenVersionFromToken(token)).isEqualTo(3L);
    }

    @Test
    void refreshTokenNaoEhAccessToken() {
        JwtTokenProvider p = provider(SECRET);
        String token = p.generateRefreshToken("admin", 0L);

        assertThat(p.isRefreshToken(token)).isTrue();
        assertThat(p.isAccessToken(token)).isFalse();
    }

    @Test
    void tokenAssinadoComOutroSegredoEhInvalido() {
        String token = provider("outro-segredo-totalmente-diferente-32+chars").generateAccessToken("admin", 0L);
        JwtTokenProvider p = provider(SECRET);

        assertThat(p.validateToken(token)).isFalse();
        assertThat(p.isAccessToken(token)).isFalse();
    }

    @Test
    void segredoPadraoEhAceitoForaDeProducao() {
        JwtTokenProvider p = provider(JwtTokenProvider.DEFAULT_DEV_SECRET, "dev");
        assertThat(p.validateToken(p.generateAccessToken("admin", 0L))).isTrue();
    }

    @Test
    void segredoPadraoImpedeSubirEmProducao() {
        assertThatThrownBy(() -> provider(JwtTokenProvider.DEFAULT_DEV_SECRET, "prod"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }
}
