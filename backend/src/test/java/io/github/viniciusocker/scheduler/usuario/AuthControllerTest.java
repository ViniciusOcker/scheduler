package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.LoginRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.RegistrarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.TokenResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.net.URI;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private AuthController authController;

    @BeforeEach
    void setUp() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("Deve retornar 201 Created com header Location e corpo PerfilUsuarioResponse ao registrar")
    void deveRegistrarUsuarioRetornandoCreatedELocation() {
        UUID id = UUID.randomUUID();
        Instant agora = Instant.now();
        var request = new RegistrarUsuarioRequest("Vinicius", "Ocker", "vinicius@exemplo.com", "SenhaForte123");
        var perfilEsperado = new PerfilUsuarioResponse(
                id, "Vinicius", "Ocker", "vinicius@exemplo.com", StatusUsuario.ATIVO, Set.of(PapelGlobal.USUARIO), agora, agora
        );

        when(usuarioService.registrar(request)).thenReturn(perfilEsperado);

        ResponseEntity<PerfilUsuarioResponse> response = authController.registrar(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(URI.create("http://localhost/usuarios/" + id), response.getHeaders().getLocation());
        assertEquals(perfilEsperado, response.getBody());
        verify(usuarioService).registrar(request);
    }

    @Test
    @DisplayName("Deve retornar 200 OK com TokenResponse ao autenticar")
    void deveAutenticarRetornandoOkEToken() {
        var request = new LoginRequest("Vinicius@exemplo.com", "SenhaForte123");
        var tokenEsperado = new TokenResponse("jwt.token.valido", 14400L);

        when(usuarioService.autenticar(request)).thenReturn(tokenEsperado);

        ResponseEntity<TokenResponse> response = authController.login(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(tokenEsperado, response.getBody());
        verify(usuarioService).autenticar(request);
    }
}