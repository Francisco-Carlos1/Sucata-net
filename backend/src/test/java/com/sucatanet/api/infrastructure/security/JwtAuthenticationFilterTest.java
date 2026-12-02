package com.sucatanet.api.infrastructure.security;

import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private JwtTokenProvider tokenProvider;
    private UserDetailsServiceImpl userDetailsService;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        tokenProvider = JwtTokenProviderTest.provider("segredo-de-teste-com-pelo-menos-32-caracteres!!");
        userDetailsService = mock(UserDetailsServiceImpl.class);
        filter = new JwtAuthenticationFilter(tokenProvider, userDetailsService);

        Usuario admin = Usuario.builder()
                .id(1L).nome("Admin").login("admin").senha("x").role(Role.ADMIN).ativo(true).tokenVersion(2L)
                .build();
        when(userDetailsService.loadUserByUsername("admin")).thenReturn(CustomUserDetails.fromUsuario(admin));
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    private void executar(String token) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/materiais");
        req.addHeader("Authorization", "Bearer " + token);
        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
    }

    @Test
    void accessTokenValidoAutentica() throws Exception {
        executar(tokenProvider.generateAccessToken("admin", 2L));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("admin");
    }

    @Test
    void refreshTokenNaoAutenticaRequisicoes() throws Exception {
        executar(tokenProvider.generateRefreshToken("admin", 2L));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void accessTokenDeSessaoInvalidadaNaoAutentica() throws Exception {
        executar(tokenProvider.generateAccessToken("admin", 1L));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
