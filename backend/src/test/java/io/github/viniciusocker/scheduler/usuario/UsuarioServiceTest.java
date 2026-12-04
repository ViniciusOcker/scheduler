package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.*;
import io.github.viniciusocker.scheduler.usuario.excecao.CredenciaisInvalidasException;
import io.github.viniciusocker.scheduler.usuario.excecao.EmailJaCadastradoException;
import io.github.viniciusocker.scheduler.usuario.excecao.UsuarioInativoOuBloqueadoException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private UsuarioService usuarioService;

    @Test
    @DisplayName("Deve registrar novo usuario normalizando email, nome e aplicando hash na senha")
    void deveRegistrarNovoUsuarioComSucesso() {
        var request = new RegistrarUsuarioRequest(
                "  Vinicius  ",
                "  Ocker Fagundes  ",
                "  VINICIUS@Exemplo.COM  ",
                "SenhaForte123"
        );

        when(usuarioRepository.existsByEmail("vinicius@exemplo.com")).thenReturn(false);
        when(passwordEncoder.encode("SenhaForte123")).thenReturn("$2a$10$hashGerado");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario u = invocation.getArgument(0);
            u.setId(UUID.randomUUID());
            u.setCriadoEm(Instant.now());
            u.setAlteradoEm(Instant.now());
            return u;
        });

        PerfilUsuarioResponse response = usuarioService.registrar(request);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario salvo = captor.getValue();

        assertEquals("Vinicius", salvo.getNome());
        assertEquals("Ocker Fagundes", salvo.getSobrenome());
        assertEquals("vinicius@exemplo.com", salvo.getEmail());
        assertEquals("$2a$10$hashGerado", salvo.getSenhaHash());
        assertEquals(StatusUsuario.ATIVO, salvo.getStatus());
        assertFalse(salvo.isAdmin());

        assertNotNull(response.id());
        assertEquals("vinicius@exemplo.com", response.email());
    }

    @Test
    @DisplayName("Deve lancar EmailJaCadastradoException quando email ja existir")
    void deveFalharQuandoEmailJaCadastrado() {
        var request = new RegistrarUsuarioRequest("Sofia", "Fagundes", "sofia@exemplo.com", "SenhaForte123");
        when(usuarioRepository.existsByEmail("sofia@exemplo.com")).thenReturn(true);

        assertThrows(EmailJaCadastradoException.class, () -> usuarioService.registrar(request));

        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    @DisplayName("Deve autenticar usuario ativo com credenciais validas e retornar token")
    void deveAutenticarUsuarioComSucesso() {
        UUID id = UUID.randomUUID();
        Usuario usuario = Usuario.builder()
                .id(id)
                .nome("Sofia")
                .sobrenome("Fagundes")
                .email("sofia@exemplo.com")
                .senhaHash("$2a$10$hashSalvo")
                .status(StatusUsuario.ATIVO)
                .build();

        var request = new LoginRequest("  SOFIA@exemplo.com ", "SenhaForte123");

        when(usuarioRepository.findByEmail("sofia@exemplo.com")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("SenhaForte123", "$2a$10$hashSalvo")).thenReturn(true);
        when(jwtService.gerarToken(id, "sofia@exemplo.com")).thenReturn("jwt.gerado.token");
        when(jwtService.getExpiracaoSegundos()).thenReturn(14400L);

        TokenResponse response = usuarioService.autenticar(request);

        assertEquals("jwt.gerado.token", response.token());
        assertEquals("Bearer", response.tipo());
        assertEquals(14400L, response.expiraEmSegundos());
    }

    @Test
    @DisplayName("Deve lancar CredenciaisInvalidasException quando email nao for encontrado")
    void deveFalharLoginQuandoEmailNaoExiste() {
        var request = new LoginRequest("inexistente@exemplo.com", "SenhaForte123");
        when(usuarioRepository.findByEmail("inexistente@exemplo.com")).thenReturn(Optional.empty());

        assertThrows(CredenciaisInvalidasException.class, () -> usuarioService.autenticar(request));

        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    @DisplayName("Deve lancar CredenciaisInvalidasException quando senha nao conferir")
    void deveFalharLoginQuandoSenhaIncorreta() {
        Usuario usuario = Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Sofia")
                .sobrenome("Fagundes")
                .email("sofia@exemplo.com")
                .senhaHash("$2a$10$hashSalvo")
                .status(StatusUsuario.ATIVO)
                .build();

        var request = new LoginRequest("sofia@exemplo.com", "SenhaErrada");

        when(usuarioRepository.findByEmail("sofia@exemplo.com")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("SenhaErrada", "$2a$10$hashSalvo")).thenReturn(false);

        assertThrows(CredenciaisInvalidasException.class, () -> usuarioService.autenticar(request));

        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName("Deve lancar UsuarioInativoOuBloqueadoException quando conta estiver INATIVA ou BLOQUEADA")
    void deveFalharLoginQuandoUsuarioInativoOuBloqueado() {
        Usuario usuarioBloqueado = Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Sofia")
                .sobrenome("Fagundes")
                .email("sofia@exemplo.com")
                .senhaHash("$2a$10$hashSalvo")
                .status(StatusUsuario.BLOQUEADO)
                .build();

        var request = new LoginRequest("sofia@exemplo.com", "SenhaForte123");

        when(usuarioRepository.findByEmail("sofia@exemplo.com")).thenReturn(Optional.of(usuarioBloqueado));
        when(passwordEncoder.matches("SenhaForte123", "$2a$10$hashSalvo")).thenReturn(true);

        assertThrows(UsuarioInativoOuBloqueadoException.class, () -> usuarioService.autenticar(request));

        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName("Deve retornar PerfilUsuarioResponse a partir do usuario autenticado")
    void deveBuscarPerfilDoUsuarioAutenticado() {
        UUID id = UUID.randomUUID();
        Instant agora = Instant.now();
        Usuario usuario = Usuario.builder()
                .id(id)
                .nome("Vinicius")
                .sobrenome("Ocker")
                .email("vinicius@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .admin(true)
                .criadoEm(agora)
                .alteradoEm(agora)
                .build();

        PerfilUsuarioResponse perfil = usuarioService.buscarPerfil(usuario);

        assertEquals(id, perfil.id());
        assertEquals("Vinicius", perfil.nome());
        assertEquals("Ocker", perfil.sobrenome());
        assertEquals("vinicius@exemplo.com", perfil.email());
        assertTrue(perfil.admin());
    }
}