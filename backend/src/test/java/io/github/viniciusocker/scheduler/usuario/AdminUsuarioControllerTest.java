package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.usuario.dto.AdminUsuarioDtos.AtualizarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AdminUsuarioDtos.CriarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AdminUsuarioDtos.GerenciarPapeisRequest;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
        Pageable pageable = PageRequest.of(0, 20);
        Instant agora = Instant.now();
        var perfil = new PerfilUsuarioResponse(
                UUID.randomUUID(), "Vinicius", "Ocker", "vinicius@exemplo.com",
                StatusUsuario.ATIVO, Set.of(PapelGlobal.USUARIO), agora, agora
        );
        Page<PerfilUsuarioResponse> pagina = new PageImpl<>(List.of(perfil), pageable, 1);

        when(usuarioService.listarComoAdmin("vin", StatusUsuario.ATIVO, PapelGlobal.USUARIO, pageable))
                .thenReturn(pagina);

        ResponseEntity<Page<PerfilUsuarioResponse>> response = controller.listarTodos(
                "vin", StatusUsuario.ATIVO, PapelGlobal.USUARIO, pageable);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getTotalElements());
        assertEquals(perfil, response.getBody().getContent().get(0));
        verify(usuarioService).listarComoAdmin("vin", StatusUsuario.ATIVO, PapelGlobal.USUARIO, pageable);
    }

    @Test
    @DisplayName("Deve criar usuario com 201 + Location e delegar ao servico")
    void deveCriarUsuario() {
        UUID id = UUID.randomUUID();
        var perfil = new PerfilUsuarioResponse(
                id, "Novo", "Usuario", "novo@exemplo.com",
                StatusUsuario.ATIVO, Set.of(PapelGlobal.USUARIO, PapelGlobal.OPERADOR),
                Instant.now(), Instant.now()
        );
        var request = new CriarUsuarioRequest(
                "Novo", "Usuario", "novo@exemplo.com", "SenhaForte123", Set.of(PapelGlobal.OPERADOR));

        when(usuarioService.criarComoAdmin(request)).thenReturn(perfil);

        ResponseEntity<PerfilUsuarioResponse> response = controller.criar(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getHeaders().getLocation());
        assertEquals("/admin/usuarios/" + id, response.getHeaders().getLocation().toString());
        assertEquals(perfil, response.getBody());
        verify(usuarioService).criarComoAdmin(request);
    }

    @Test
    @DisplayName("Deve atualizar dados basicos do usuario e delegar ao servico")
    void deveAtualizarUsuario() {
        UUID usuarioId = UUID.randomUUID();
        var request = new AtualizarUsuarioRequest("Novo", "Sobrenome");
        var perfil = new PerfilUsuarioResponse(
                usuarioId, "Novo", "Sobrenome", "novo@exemplo.com",
                StatusUsuario.ATIVO, Set.of(PapelGlobal.USUARIO), Instant.now(), Instant.now()
        );

        when(usuarioService.atualizarComoAdmin(usuarioId, request)).thenReturn(perfil);

        ResponseEntity<PerfilUsuarioResponse> response = controller.atualizar(usuarioId, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Novo", response.getBody().nome());
        verify(usuarioService).atualizarComoAdmin(usuarioId, request);
    }

    @Test
    @DisplayName("Deve gerenciar papeis globais do usuario e delegar ao servico")
    void deveGerenciarPapeis() {
        UUID usuarioId = UUID.randomUUID();
        var request = new GerenciarPapeisRequest(Set.of(PapelGlobal.AUDITOR));
        var perfil = new PerfilUsuarioResponse(
                usuarioId, "Admin", "Global", "admin@exemplo.com",
                StatusUsuario.ATIVO, Set.of(PapelGlobal.USUARIO, PapelGlobal.AUDITOR),
                Instant.now(), Instant.now()
        );

        when(usuarioService.gerenciarPapeisComoAdmin(usuarioId, request)).thenReturn(perfil);

        ResponseEntity<PerfilUsuarioResponse> response = controller.gerenciarPapeis(usuarioId, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(2, response.getBody().papeisGlobais().size());
        verify(usuarioService).gerenciarPapeisComoAdmin(usuarioId, request);
    }
}
