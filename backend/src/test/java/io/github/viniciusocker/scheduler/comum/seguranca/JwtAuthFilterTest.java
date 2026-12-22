package io.github.viniciusocker.scheduler.comum.seguranca;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private JwtAuthFilter jwtAuthFilter;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Deve seguir cadeia sem autenticar quando cabecalho Authorization estiver ausente ou sem Bearer")
    void deveIgnorarQuandoSemBearerToken() throws ServletException, IOException {
        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(jwtService, usuarioRepository);

        request.addHeader("Authorization", "Basic abc123");
        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain, times(2)).doFilter(request, response);
        verifyNoInteractions(jwtService, usuarioRepository);
    }

    @Test
    @DisplayName("Deve autenticar usuario ativo comum com ROLE_USUARIO")
    void deveAutenticarUsuarioAtivoComum() throws ServletException, IOException {
        UUID usuarioId = UUID.randomUUID();
        Usuario usuario = Usuario.builder()
                .id(usuarioId)
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("Vinicius@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(Set.of(PapelGlobal.USUARIO))
                .build();

        request.addHeader("Authorization", "Bearer token.valido");
        when(jwtService.extrairUsuarioId("token.valido")).thenReturn(usuarioId);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals(usuario, auth.getPrincipal());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_USUARIO")));
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Deve atribuir ROLE_SYSADMIN quando usuario ativo for administrador do sistema")
    void deveAtribuirRoleSysAdminParaAdministrador() throws ServletException, IOException {
        UUID usuarioId = UUID.randomUUID();
        Usuario admin = Usuario.builder()
                .id(usuarioId)
                .nome("Vinicius")
                .sobrenome("Ocker")
                .email("admin@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(Set.of(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN))
                .build();

        request.addHeader("Authorization", "Bearer token.admin");
        when(jwtService.extrairUsuarioId("token.admin")).thenReturn(usuarioId);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(admin));

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SYSADMIN")));
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Nao deve autenticar quando usuario estiver INATIVO ou EXCLUIDO")
    void naoDeveAutenticarUsuarioInativoOuExcluido() throws ServletException, IOException {
        UUID idInativo = UUID.randomUUID();
        Usuario inativo = Usuario.builder()
                .id(idInativo)
                .nome("Inativo")
                .sobrenome("Teste")
                .email("inativo@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.INATIVO)
                .build();

        request.addHeader("Authorization", "Bearer token.inativo");
        when(jwtService.extrairUsuarioId("token.inativo")).thenReturn(idInativo);
        when(usuarioRepository.findById(idInativo)).thenReturn(Optional.of(inativo));

        jwtAuthFilter.doFilterInternal(request, response, filterChain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        UUID idExcluido = UUID.randomUUID();
        Usuario excluido = Usuario.builder()
                .id(idExcluido)
                .nome("Excluido")
                .sobrenome("Teste")
                .email("excluido@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.EXCLUIDO)
                .build();

        MockHttpServletRequest requestExcluido = new MockHttpServletRequest();
        requestExcluido.addHeader("Authorization", "Bearer token.excluido");
        when(jwtService.extrairUsuarioId("token.excluido")).thenReturn(idExcluido);
        when(usuarioRepository.findById(idExcluido)).thenReturn(Optional.of(excluido));

        jwtAuthFilter.doFilterInternal(requestExcluido, response, filterChain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain, times(2)).doFilter(any(), any());
    }

    @Test
    @DisplayName("Nao deve autenticar nem interromper requisicao quando token for invalido ou usuario nao existir")
    void naoDeveAutenticarQuandoTokenInvalidoOuUsuarioInexistente() throws ServletException, IOException {
        request.addHeader("Authorization", "Bearer token.adulterado");
        when(jwtService.extrairUsuarioId("token.adulterado")).thenThrow(new JwtException("Assinatura invalida"));

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Nao deve sobrescrever autenticacao ja existente no SecurityContext")
    void naoDeveSobrescreverAutenticacaoExistente() throws ServletException, IOException {
        UUID usuarioId = UUID.randomUUID();
        var authExistente = new UsernamePasswordAuthenticationToken("ja-autenticado", null, List.of());
        SecurityContextHolder.getContext().setAuthentication(authExistente);

        request.addHeader("Authorization", "Bearer token.valido");
        when(jwtService.extrairUsuarioId("token.valido")).thenReturn(usuarioId);

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertSame(authExistente, SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(usuarioRepository);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Deve seguir cadeia sem autenticar quando cabecalho Bearer tiver token vazio ou em branco")
    void deveIgnorarQuandoBearerTokenEstiverEmBranco() throws ServletException, IOException {
        request.addHeader("Authorization", "Bearer    ");

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(jwtService, usuarioRepository);
    }
}