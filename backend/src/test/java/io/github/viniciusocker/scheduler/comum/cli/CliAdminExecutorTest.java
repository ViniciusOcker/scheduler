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

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CliAdminExecutorTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private CliAdminExecutor executor;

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

    // ---------------------------------------------------------------- promoção

    @Test
    @DisplayName("Deve conceder o papel SYSADMIN ao usuario existente e sair com codigo 0")
    void devePromoverUsuarioExistente() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        int codigo = executor.executar(new String[]{"--promote-admin=admin@exemplo.com"});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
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

        int codigo = executor.executar(new String[]{"--promote-admin=  ADMIN@Exemplo.COM  "});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
        verify(usuarioRepository).findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO);
    }

    @Test
    @DisplayName("Deve ser idempotente: usuario ja SYSADMIN nao e gravado novamente")
    void promoverDeveSerIdempotente() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        int codigo = executor.executar(new String[]{"--promote-admin=admin@exemplo.com"});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
        assertEquals(1L, usuario.getPapeisGlobais().stream().filter(PapelGlobal.SYSADMIN::equals).count());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Deve falhar com codigo 1 quando o usuario nao existe")
    void promoverDeveFalharQuandoUsuarioNaoExiste() {
        when(usuarioRepository.findByEmailAndStatusNot("inexistente@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());

        int codigo = executor.executar(new String[]{"--promote-admin=inexistente@exemplo.com"});

        assertEquals(CliAdminExecutor.FALHA, codigo);
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Deve falhar com codigo 1 quando o e-mail informado for vazio ou ausente")
    void promoverDeveFalharQuandoEmailVazio() {
        assertEquals(CliAdminExecutor.FALHA, executor.executar(new String[]{"--promote-admin="}));
        assertEquals(CliAdminExecutor.FALHA, executor.executar(new String[]{"--promote-admin"}));

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Resultado da promacao deve expressar os tres cenarios possiveis")
    void promoverResultadoDeveExpressarCenarios() {
        when(usuarioRepository.findByEmailAndStatusNot("novo@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuarioComPapeis(PapelGlobal.USUARIO)));
        assertEquals(CliAdminExecutor.Resultado.PROMVIDO, executor.promover("novo@exemplo.com"));

        when(usuarioRepository.findByEmailAndStatusNot("ja@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuarioComPapeis(PapelGlobal.SYSADMIN)));
        assertEquals(CliAdminExecutor.Resultado.JA_POSSEI_A_PAPEL, executor.promover("ja@exemplo.com"));

        when(usuarioRepository.findByEmailAndStatusNot("sumido@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());
        assertEquals(CliAdminExecutor.Resultado.USUARIO_NAO_ENCONTRADO, executor.promover("sumido@exemplo.com"));
    }

    // ---------------------------------------------------------------- revogação

    @Test
    @DisplayName("Deve revogar o papel SYSADMIN do usuario existente preservando o papel base")
    void deveDemoverUsuarioExistente() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        int codigo = executor.executar(new String[]{"--demote-admin=admin@exemplo.com"});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
        assertFalse(usuario.possuiPapel(PapelGlobal.SYSADMIN));
        assertTrue(usuario.possuiPapel(PapelGlobal.USUARIO), "Papel base USUARIO nunca deve ser removido");
        verify(usuarioRepository).save(usuario);
    }

    @Test
    @DisplayName("Deve aceitar o alias --remove-admin para revogacao")
    void deveDemoverViaAliasRemoveAdmin() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        int codigo = executor.executar(new String[]{"--remove-admin=admin@exemplo.com"});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
        assertFalse(usuario.possuiPapel(PapelGlobal.SYSADMIN));
    }

    @Test
    @DisplayName("Deve ser idempotente: usuario sem SYSADMIN nao e gravado na revogacao")
    void demoverDeveSerIdempotente() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO, PapelGlobal.OPERADOR);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        int codigo = executor.executar(new String[]{"--demote-admin=admin@exemplo.com"});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
        assertTrue(usuario.possuiPapel(PapelGlobal.OPERADOR), "Outros papeis nao administrativos devem ser preservados");
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Deve falhar com codigo 1 na revogacao quando o usuario nao existe")
    void demoverDeveFalharQuandoUsuarioNaoExiste() {
        when(usuarioRepository.findByEmailAndStatusNot("inexistente@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());

        int codigo = executor.executar(new String[]{"--demote-admin=inexistente@exemplo.com"});

        assertEquals(CliAdminExecutor.FALHA, codigo);
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Deve falhar com codigo 1 na revogacao quando o e-mail informado for vazio ou ausente")
    void demoverDeveFalharQuandoEmailVazio() {
        assertEquals(CliAdminExecutor.FALHA, executor.executar(new String[]{"--demote-admin="}));
        assertEquals(CliAdminExecutor.FALHA, executor.executar(new String[]{"--remove-admin"}));

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Resultado da revogacao deve expressar os tres cenarios possiveis")
    void demoverResultadoDeveExpressarCenarios() {
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuarioComPapeis(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN)));
        assertEquals(CliAdminExecutor.Resultado.DEMOTIDO, executor.demover("admin@exemplo.com"));

        when(usuarioRepository.findByEmailAndStatusNot("comum@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuarioComPapeis(PapelGlobal.USUARIO)));
        assertEquals(CliAdminExecutor.Resultado.JA_NAO_POSSEI_A_PAPEL, executor.demover("comum@exemplo.com"));

        when(usuarioRepository.findByEmailAndStatusNot("sumido@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());
        assertEquals(CliAdminExecutor.Resultado.USUARIO_NAO_ENCONTRADO, executor.demover("sumido@exemplo.com"));
    }

    // ------------------------------------------------------------- erros de uso

    @Test
    @DisplayName("Deve falhar com codigo 1 quando nenhum comando administrativo foi informado")
    void executarSemComandoDeveFalhar() {
        int codigo = executor.executar(new String[]{"--server.port=0"});

        assertEquals(CliAdminExecutor.FALHA, codigo);
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Deve falhar com codigo 1 quando ha comandos administrativos conflitantes")
    void executarComConflitoDeveFalhar() {
        int codigo = executor.executar(new String[]{
                "--promote-admin=a@exemplo.com", "--demote-admin=b@exemplo.com"});

        assertEquals(CliAdminExecutor.FALHA, codigo);
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Ciclo completo: promover e depois revogar o mesmo usuario")
    void cicloPromoverEDemover() {
        Usuario usuario = usuarioComPapeis(PapelGlobal.USUARIO);
        when(usuarioRepository.findByEmailAndStatusNot("admin@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));

        assertEquals(CliAdminExecutor.SUCESSO, executor.executar(new String[]{"--promote-admin=admin@exemplo.com"}));
        assertTrue(usuario.isSysAdmin());

        assertEquals(CliAdminExecutor.SUCESSO, executor.executar(new String[]{"--demote-admin=admin@exemplo.com"}));
        assertFalse(usuario.isSysAdmin());

        verify(usuarioRepository, org.mockito.Mockito.times(2)).save(usuario);
    }
}