package io.github.viniciusocker.scheduler.comum.cli;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromoverAdminRunnerTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private PromoverAdminRunner runner;

    private Usuario usuarioComPapeis(PapelGlobal... papeis) {
        return Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Admin")
                .sobrenome("Root")
                .email("admin@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(new HashSet<>(Set.of(papeis)))
                .build();
    }

    @Test
    @DisplayName("Nao deve tocar no repositorio quando a opcao --promote-admin nao e informada")
    void naoDeveExecutarSemOpcao() {
        var codigo = runner.executar(new DefaultApplicationArguments());

        assertTrue(codigo.isEmpty());
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("run() nao deve encerrar o JVM quando a opcao nao foi informada (subida normal da API)")
    void runNaoDeveEncerrarSemOpcao() {
        runner.run(new DefaultApplicationArguments("--server.port=0"));

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Deve conceder o papel SYSADMIN ao usuario existente e sair com codigo 0")
    void devePromoverUsuarioExistente() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        var codigo = runner.executar(new DefaultApplicationArguments("--promote-admin=admin@exemplo.com"));

        assertEquals(0, codigo.getAsInt());
        assertTrue(usuario.possuiPapel(PapelGlobal.SYSADMIN));
        assertTrue(usuario.possuiPapel(PapelGlobal.USUARIO), "Papel base USUARIO deve ser preservado");

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertEquals(usuario.getId(), captor.getValue().getId());
    }

    @Test
    @DisplayName("Deve normalizar o e-mail informado (espacos e caixa alta) antes de buscar")
    void deveNormalizarEmail() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        var codigo = runner.executar(new DefaultApplicationArguments("--promote-admin=  ADMIN@Exemplo.COM  "));

        assertEquals(0, codigo.getAsInt());
        verify(usuarioRepository).findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO);
    }

    @Test
    @DisplayName("Deve ser idempotente: usuario ja SYSADMIN nao e gravado novamente")
    void deveSerIdempotente() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        var codigo = runner.executar(new DefaultApplicationArguments("--promote-admin=admin@exemplo.com"));

        assertEquals(0, codigo.getAsInt());
        assertEquals(1L, usuario.getPapeisGlobais().stream().filter(PapelGlobal.SYSADMIN::equals).count());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Deve falhar com codigo 1 quando o usuario nao existe")
    void deveFalharQuandoUsuarioNaoExiste() {
        when(usuarioRepository.findByEmailAndStatusNot("inexistente@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());

        var codigo = runner.executar(new DefaultApplicationArguments("--promote-admin=inexistente@exemplo.com"));

        assertEquals(1, codigo.getAsInt());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Deve falhar com codigo 1 quando o e-mail informado for vazio ou ausente")
    void deveFalharQuandoEmailVazio() {
        assertEquals(1, runner.executar(new DefaultApplicationArguments("--promote-admin=")).getAsInt());
        assertEquals(1, runner.executar(new DefaultApplicationArguments("--promote-admin")).getAsInt());

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Resultado da promacao deve expressar os tres cenarios possiveis")
    void resultadoDeveExpressarCenarios() {
        when(usuarioRepository.findByEmailAndStatusNot("novo@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuarioComPapeis(PapelGlobal.USUARIO)));
        assertEquals(PromoverAdminRunner.Resultado.PROMVIDO, runner.promover("novo@exemplo.com"));

        when(usuarioRepository.findByEmailAndStatusNot("ja@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuarioComPapeis(PapelGlobal.SYSADMIN)));
        assertEquals(PromoverAdminRunner.Resultado.JA_POSSEI_A_PAPEL, runner.promover("ja@exemplo.com"));

        when(usuarioRepository.findByEmailAndStatusNot("sumido@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());
        assertEquals(PromoverAdminRunner.Resultado.USUARIO_NAO_ENCONTRADO, runner.promover("sumido@exemplo.com"));
    }
}
