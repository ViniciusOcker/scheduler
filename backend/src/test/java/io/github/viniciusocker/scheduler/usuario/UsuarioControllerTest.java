package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.UsuarioResumoResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private UsuarioController usuarioController;

    @Test
    @DisplayName("Deve retornar 200 OK com o perfil do usuario autenticado")
    void deveRetornarPerfilDoUsuarioAutenticado() {
        UUID id = UUID.randomUUID();
        Instant agora = Instant.now();
        Usuario usuario = Usuario.builder()
                .id(id)
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("vinicius@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(Set.of(PapelGlobal.USUARIO))
                .criadoEm(agora)
                .alteradoEm(agora)
                .build();

        var perfilEsperado = PerfilUsuarioResponse.de(usuario);
        when(usuarioService.buscarPerfil(usuario)).thenReturn(perfilEsperado);

        ResponseEntity<PerfilUsuarioResponse> response = usuarioController.meuPerfil(usuario);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(perfilEsperado, response.getBody());
        verify(usuarioService).buscarPerfil(usuario);
    }

    @Test
    @DisplayName("Deve retornar 200 OK com pagina de usuarios resumidos na busca por termo")
    void deveBuscarUsuariosPorTermo() {
        Pageable pageable = PageRequest.of(0, 10);
        var resumo = new UsuarioResumoResponse(UUID.randomUUID(), "Vinicius", "Ocker", "vinicius@exemplo.com");
        Page<UsuarioResumoResponse> pagina = new PageImpl<>(List.of(resumo), pageable, 1);

        when(usuarioService.buscarAtivosPorTermo("vin", pageable)).thenReturn(pagina);

        ResponseEntity<Page<UsuarioResumoResponse>> response = usuarioController.buscarPorTermo("vin", pageable);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getTotalElements());
        assertEquals(resumo, response.getBody().getContent().get(0));
        verify(usuarioService).buscarAtivosPorTermo("vin", pageable);
    }
}