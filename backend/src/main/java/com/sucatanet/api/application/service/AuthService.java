package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.*;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.UsuarioRepository;
import com.sucatanet.api.infrastructure.security.CustomUserDetails;
import com.sucatanet.api.infrastructure.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UsuarioRepository usuarioRepository;

    public LoginResponse login(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getLogin(), request.getSenha()));

            CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();

            String accessToken = jwtTokenProvider.generateAccessToken(userDetails.getUsername());
            String refreshToken = jwtTokenProvider.generateRefreshToken(userDetails.getUsername());

            Usuario usuario = usuarioRepository.findByLoginAndAtivoTrue(userDetails.getUsername())
                    .orElseThrow(() -> new BadCredentialsException("Usuário não encontrado"));

            return LoginResponse.builder()
                    .accessToken(accessToken)
                    .refreshToken(refreshToken)
                    .usuario(UsuarioResponse.fromEntity(usuario))
                    .build();

        } catch (BadCredentialsException e) {
            throw new BadCredentialsException("Login ou senha inválidos");
        }
    }

    public LoginResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();

        if (!jwtTokenProvider.validateToken(refreshToken) || !jwtTokenProvider.isRefreshToken(refreshToken)) {
            throw new BadCredentialsException("Refresh token inválido ou expirado");
        }

        String username = jwtTokenProvider.getUsernameFromToken(refreshToken);
        String newAccessToken = jwtTokenProvider.generateAccessToken(username);

        Usuario usuario = usuarioRepository.findByLoginAndAtivoTrue(username)
                .orElseThrow(() -> new BadCredentialsException("Usuário não encontrado"));

        return LoginResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(refreshToken)
                .usuario(UsuarioResponse.fromEntity(usuario))
                .build();
    }

    public UsuarioResponse getCurrentUser() {
        CustomUserDetails userDetails = (CustomUserDetails) SecurityContextHolder
                .getContext().getAuthentication().getPrincipal();

        Usuario usuario = usuarioRepository.findByLoginAndAtivoTrue(userDetails.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Usuário não encontrado"));

        return UsuarioResponse.fromEntity(usuario);
    }

    public Usuario getAuthenticatedUsuario() {
        CustomUserDetails userDetails = (CustomUserDetails) SecurityContextHolder
                .getContext().getAuthentication().getPrincipal();

        return usuarioRepository.findByLoginAndAtivoTrue(userDetails.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Usuário não encontrado"));
    }
}
