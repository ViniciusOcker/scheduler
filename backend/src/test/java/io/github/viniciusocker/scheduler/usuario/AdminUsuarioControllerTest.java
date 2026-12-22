package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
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
class AdminUsuarioControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private AdminUsuarioController controller;

    @Test
    @DisplayName("Deve retornar 200 OK com pagina de usuarios na listagem administrativa")
    void deveListarTodosComoAdmin() {
        Usuario admin = Usuario.builder()
                .id(UUID.randomUUID())
                .papeisGlobais(Set.of(PapelGlobal.SYSADMIN))
                .build();
        Pageable pageable = PageRequest.of(0, 20);
        Instant agora = Instant.now();
        var perfil = new PerfilUsuarioResponse(
                UUID.randomUUID(), "Vinicius", "Ocker", "vinicius@exemplo.com",
                StatusUsuario.ATIVO, Set.of(PapelGlobal.USUARIO), agora, agora
        );
        Page<PerfilUsuarioResponse> pagina = new PageImpl<>(List.of(perfil), pageable, 1);

        when(usuarioService.listarComoAdmin(admin, "vin", StatusUsuario.ATIVO, PapelGlobal.USUARIO, pageable))
                .thenReturn(pagina);

        ResponseEntity<Page<PerfilUsuarioResponse>> response = controller.listarTodos(
                admin, "vin", StatusUsuario.ATIVO, PapelGlobal.USUARIO, pageable);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getTotalElements());
        assertEquals(perfil, response.getBody().getContent().get(0));
        verify(usuarioService).listarComoAdmin(admin, "vin", StatusUsuario.ATIVO, PapelGlobal.USUARIO, pageable);
    }
}