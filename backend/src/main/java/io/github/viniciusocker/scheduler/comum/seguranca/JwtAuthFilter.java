package io.github.viniciusocker.scheduler.comum.seguranca;

import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
        if (token.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            UUID usuarioId = jwtService.extrairUsuarioId(token);
            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                usuarioRepository.findById(usuarioId)
                        .filter(Usuario::estaAtivo)
                        .ifPresent(usuario -> autenticarUsuario(usuario, request));
            }
        } catch (JwtException | IllegalArgumentException ignored) {
            // Token invalido, malformado ou expirado: segue sem autenticar
        }

        filterChain.doFilter(request, response);
    }

    private void autenticarUsuario(Usuario usuario, HttpServletRequest request) {
        List<SimpleGrantedAuthority> authorities = usuario.getPapeisGlobais().stream()
                .map(papel -> new SimpleGrantedAuthority(papel.getAuthority()))
                .toList();

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(usuario, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}