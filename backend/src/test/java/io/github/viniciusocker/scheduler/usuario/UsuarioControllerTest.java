package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.punicao.Punicao;
import io.github.viniciusocker.scheduler.punicao.PunicaoService;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.TipoPunicao;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.HistoricoPunicoesResponse;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.PunicaoResponse;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @Mock
    private PunicaoService punicaoService;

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
    @DisplayName("Deve retornar 200 OK com o perfil atualizado ao editar o proprio perfil (PATCH /usuarios/me)")
    void deveAtualizarOMeuPerfil() {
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

        var request = new io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.AtualizarMeuPerfilRequest(
                "Novo Nome", "Novo Sobrenome");
        var perfilAtualizado = new PerfilUsuarioResponse(
                id, "Novo Nome", "Novo Sobrenome", "vinicius@exemplo.com",
                StatusUsuario.ATIVO, Set.of(PapelGlobal.USUARIO), agora, agora);
        when(usuarioService.atualizarMeuPerfil(usuario, request)).thenReturn(perfilAtualizado);

        ResponseEntity<PerfilUsuarioResponse> response = usuarioController.atualizarMeuPerfil(request, usuario);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Novo Nome", response.getBody().nome());
        assertEquals("Novo Sobrenome", response.getBody().sobrenome());
        verify(usuarioService).atualizarMeuPerfil(usuario, request);
    }

    @Test
    @DisplayName("Deve retornar 200 OK com lista vazia e zero strikes quando o usuario nao possuir punicoes")
    void deveRetornarListaVaziaDePunicoes() {
        Usuario usuario = Usuario.builder().id(UUID.randomUUID()).build();
        when(punicaoService.contarStrikes(TipoAlvoPunicao.USUARIO, usuario.getId())).thenReturn(0L);
        when(punicaoService.listarPunicoesDoUsuario(usuario.getId())).thenReturn(List.of());

        ResponseEntity<HistoricoPunicoesResponse> response = usuarioController.minhasPunicoes(usuario);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(0L, response.getBody().strikes());
        assertTrue(response.getBody().punicoes().isEmpty());
        verify(punicaoService).listarPunicoesDoUsuario(usuario.getId());
        verify(punicaoService).contarStrikes(TipoAlvoPunicao.USUARIO, usuario.getId());
    }

    @Test
    @DisplayName("Deve retornar apenas as punicoes do usuario autenticado, com statusativa e expiracao")
    void deveRetornarPunicoesDoUsuarioAutenticado() {
        Usuario usuario = Usuario.builder().id(UUID.randomUUID()).build();
        Instant expiracao = Instant.now().plusSeconds(3600);
        Punicao ativa = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(usuario.getId())
                .tipo(TipoPunicao.LIMITACAO)
                .motivo("Spam")
                .aplicadoPorId(UUID.randomUUID())
                .expiraEm(expiracao)
                .criadoEm(Instant.now())
                .build();
        Punicao revogada = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(usuario.getId())
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Aviso pontual")
                .aplicadoPorId(UUID.randomUUID())
                .ativa(false)
                .criadoEm(Instant.now())
                .build();

        when(punicaoService.contarStrikes(TipoAlvoPunicao.USUARIO, usuario.getId())).thenReturn(3L);
        when(punicaoService.listarPunicoesDoUsuario(usuario.getId())).thenReturn(List.of(ativa, revogada));

        ResponseEntity<HistoricoPunicoesResponse> response = usuarioController.minhasPunicoes(usuario);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(3L, response.getBody().strikes());
        assertEquals(2, response.getBody().punicoes().size());

        PunicaoResponse primeira = response.getBody().punicoes().get(0);
        assertEquals(ativa.getId(), primeira.id());
        assertEquals(TipoPunicao.LIMITACAO, primeira.tipo());
        assertEquals(usuario.getId(), primeira.alvoId());
        assertTrue(primeira.ativa());
        assertEquals(expiracao, primeira.expiraEm());

        PunicaoResponse segunda = response.getBody().punicoes().get(1);
        assertEquals(revogada.getId(), segunda.id());
        assertEquals(false, segunda.ativa());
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