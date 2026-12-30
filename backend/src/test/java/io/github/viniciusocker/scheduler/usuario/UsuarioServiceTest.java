package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.usuario.dto.AdminUsuarioDtos.*;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.*;
import io.github.viniciusocker.scheduler.usuario.excecao.CredenciaisInvalidasException;
import io.github.viniciusocker.scheduler.usuario.excecao.EmailJaCadastradoException;
import io.github.viniciusocker.scheduler.usuario.excecao.UsuarioNaoEncontradaException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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

    @Mock
    private AuditoriaLogService auditoriaLog;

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

        when(usuarioRepository.existsByEmailAndStatusNot("vinicius@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(false);
        when(passwordEncoder.encode("SenhaForte123")).thenReturn("$2a$10$hashGerado");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario u = invocation.getArgument(0);
            return Usuario.builder()
                    .id(UUID.randomUUID())
                    .nome(u.getNome())
                    .sobrenome(u.getSobrenome())
                    .email(u.getEmail())
                    .senhaHash(u.getSenhaHash())
                    .status(u.getStatus())
                    .papeisGlobais(u.getPapeisGlobais())
                    .criadoEm(Instant.now())
                    .alteradoEm(Instant.now())
                    .build();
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
        assertFalse(salvo.isSysAdmin());
        assertTrue(salvo.possuiPapel(PapelGlobal.USUARIO));

        assertNotNull(response.id());
        assertEquals("vinicius@exemplo.com", response.email());
    }

    @Test
    @DisplayName("Deve lancar EmailJaCadastradoException quando email ativo ou inativo ja existir")
    void deveFalharQuandoEmailJaCadastrado() {
        var request = new RegistrarUsuarioRequest("Vinicius", "Fagundes", "vinicius@exemplo.com", "SenhaForte123");
        when(usuarioRepository.existsByEmailAndStatusNot("vinicius@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(true);

        assertThrows(EmailJaCadastradoException.class, () -> usuarioService.registrar(request));

        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    @DisplayName("Deve autenticar usuario ativo, registrar login e retornar token JWT")
    void deveAutenticarUsuarioComSucesso() {
        UUID id = UUID.randomUUID();
        Set<PapelGlobal> papeis = Set.of(PapelGlobal.USUARIO);
        Usuario usuario = Usuario.builder()
                .id(id)
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("vinicius@exemplo.com")
                .senhaHash("$2a$10$hashSalvo")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(papeis)
                .build();

        var request = new LoginRequest("  VINICIUS@exemplo.com ", "SenhaForte123");

        when(usuarioRepository.findByEmailAndStatusNot("vinicius@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("SenhaForte123", "$2a$10$hashSalvo")).thenReturn(true);
        when(jwtService.gerarToken(id, papeis)).thenReturn("jwt.gerado.token");
        when(jwtService.getExpiracaoSegundos()).thenReturn(14400L);

        TokenResponse response = usuarioService.autenticar(request);

        assertEquals("jwt.gerado.token", response.token());
        assertEquals("Bearer", response.tipo());
        assertEquals(14400L, response.expiraEmSegundos());
        assertNotNull(usuario.getUltimoLoginEm());
        assertNotNull(usuario.getUltimaAtividadeEm());
        verify(usuarioRepository).save(usuario);
    }

    @Test
    @DisplayName("Deve reativar automaticamente usuario INATIVO ao autenticar com credenciais validas")
    void deveReativarUsuarioInativoNoLogin() {
        UUID id = UUID.randomUUID();
        Set<PapelGlobal> papeis = Set.of(PapelGlobal.USUARIO);
        Usuario inativo = Usuario.builder()
                .id(id)
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("vinicius@exemplo.com")
                .senhaHash("$2a$10$hashSalvo")
                .status(StatusUsuario.INATIVO)
                .papeisGlobais(papeis)
                .build();

        var request = new LoginRequest("vinicius@exemplo.com", "SenhaForte123");

        when(usuarioRepository.findByEmailAndStatusNot("vinicius@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(inativo));
        when(passwordEncoder.matches("SenhaForte123", "$2a$10$hashSalvo")).thenReturn(true);
        when(jwtService.gerarToken(id, papeis)).thenReturn("jwt.reativado");
        when(jwtService.getExpiracaoSegundos()).thenReturn(3600L);

        TokenResponse response = usuarioService.autenticar(request);

        assertEquals(StatusUsuario.ATIVO, inativo.getStatus());
        assertEquals("jwt.reativado", response.token());
        verify(usuarioRepository).save(inativo);
    }

    @Test
    @DisplayName("Deve lancar CredenciaisInvalidasException quando email nao for encontrado ou estiver EXCLUIDO")
    void deveFalharLoginQuandoEmailNaoExisteOuExcluido() {
        var request = new LoginRequest("inexistente@exemplo.com", "SenhaForte123");
        when(usuarioRepository.findByEmailAndStatusNot("inexistente@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());

        assertThrows(CredenciaisInvalidasException.class, () -> usuarioService.autenticar(request));

        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    @DisplayName("Deve lancar CredenciaisInvalidasException quando senha nao conferir")
    void deveFalharLoginQuandoSenhaIncorreta() {
        Usuario usuario = Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("vinicius@exemplo.com")
                .senhaHash("$2a$10$hashSalvo")
                .status(StatusUsuario.ATIVO)
                .build();

        var request = new LoginRequest("vinicius@exemplo.com", "SenhaErrada");

        when(usuarioRepository.findByEmailAndStatusNot("vinicius@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("SenhaErrada", "$2a$10$hashSalvo")).thenReturn(false);

        assertThrows(CredenciaisInvalidasException.class, () -> usuarioService.autenticar(request));

        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName("Login bem-sucedido gera evento de auditoria LOGIN_SUCESSO com ator e e-mail")
    void loginSucessoDeveGerarAuditoria() {
        UUID id = UUID.randomUUID();
        Usuario usuario = Usuario.builder()
                .id(id)
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("vinicius@exemplo.com")
                .senhaHash("$2a$10$hashSalvo")
                .status(StatusUsuario.ATIVO)
                .build();
        when(usuarioRepository.findByEmailAndStatusNot("vinicius@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("SenhaForte123", "$2a$10$hashSalvo")).thenReturn(true);
        when(jwtService.gerarToken(id, usuario.getPapeisGlobais())).thenReturn("jwt.token");
        when(jwtService.getExpiracaoSegundos()).thenReturn(14400L);

        usuarioService.autenticar(new LoginRequest("vinicius@exemplo.com", "SenhaForte123"));

        ArgumentCaptor<EventoAuditoria> captor = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(auditoriaLog).registrar(captor.capture());
        assertEquals(EventosAuditoria.LOGIN_SUCESSO, captor.getValue().eventType());
        assertEquals(id, captor.getValue().actorUuid());
        assertEquals(id, captor.getValue().targetUuid());
        assertEquals("vinicius@exemplo.com", captor.getValue().email());
    }

    @Test
    @DisplayName("Toda falha de login gera evento LOGIN_FALHOU (senha incorreta e e-mail inexistente)")
    void falhaDeLoginDeveGerarAuditoriaComMotivo() {
        UUID id = UUID.randomUUID();
        Usuario usuario = Usuario.builder()
                .id(id)
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("vinicius@exemplo.com")
                .senhaHash("$2a$10$hashSalvo")
                .status(StatusUsuario.ATIVO)
                .build();
        when(usuarioRepository.findByEmailAndStatusNot("vinicius@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("SenhaErrada", "$2a$10$hashSalvo")).thenReturn(false);

        assertThrows(CredenciaisInvalidasException.class,
                () -> usuarioService.autenticar(new LoginRequest("vinicius@exemplo.com", "SenhaErrada")));

        // Segunda falha: e-mail inexistente (sem ator)
        when(usuarioRepository.findByEmailAndStatusNot("ninguem@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());

        assertThrows(CredenciaisInvalidasException.class,
                () -> usuarioService.autenticar(new LoginRequest("ninguem@exemplo.com", "SenhaForte123")));

        // Um unico verify ao final: capturar as duas chamadas sem acumular valores
        ArgumentCaptor<EventoAuditoria> captor = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(auditoriaLog, times(2)).registrar(captor.capture());

        EventoAuditoria senhaIncorreta = captor.getAllValues().get(0);
        assertEquals(EventosAuditoria.LOGIN_FALHOU, senhaIncorreta.eventType());
        assertTrue(senhaIncorreta.descricao().contains("senha incorreta"));

        EventoAuditoria emailInexistente = captor.getAllValues().get(1);
        assertEquals(EventosAuditoria.LOGIN_FALHOU, emailInexistente.eventType());
        assertNull(emailInexistente.actorUuid());
        assertTrue(emailInexistente.descricao().contains("nao encontrado"));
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
                .papeisGlobais(Set.of(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN))
                .criadoEm(agora)
                .alteradoEm(agora)
                .build();

        PerfilUsuarioResponse perfil = usuarioService.buscarPerfil(usuario);

        assertEquals(id, perfil.id());
        assertEquals("Vinicius", perfil.nome());
        assertEquals("Ocker", perfil.sobrenome());
        assertEquals("vinicius@exemplo.com", perfil.email());
        assertTrue(perfil.papeisGlobais().contains(PapelGlobal.SYSADMIN));
    }

    @Test
    @DisplayName("Deve retornar pagina vazia ao buscar usuarios ativos com termo nulo, em branco ou menor que 3 caracteres")
    void deveRetornarPaginaVaziaParaTermoCurtoOuNulo() {
        Pageable pageable = PageRequest.of(0, 10);

        assertTrue(usuarioService.buscarAtivosPorTermo(null, pageable).isEmpty());
        assertTrue(usuarioService.buscarAtivosPorTermo("   ", pageable).isEmpty());
        assertTrue(usuarioService.buscarAtivosPorTermo("vi", pageable).isEmpty());

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Deve buscar usuarios ativos por termo normalizado e mapear para UsuarioResumoResponse")
    void deveBuscarUsuariosAtivosPorTermo() {
        Pageable pageable = PageRequest.of(0, 10);
        Usuario usuario = Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Vinicius")
                .sobrenome("Ocker")
                .email("vinicius@exemplo.com")
                .status(StatusUsuario.ATIVO)
                .build();

        when(usuarioRepository.buscarPorTermoEStatus("vin", StatusUsuario.ATIVO, pageable))
                .thenReturn(new PageImpl<>(List.of(usuario), pageable, 1));

        Page<UsuarioResumoResponse> resultado = usuarioService.buscarAtivosPorTermo("  vin  ", pageable);

        assertEquals(1, resultado.getTotalElements());
        assertEquals(usuario.getId(), resultado.getContent().get(0).id());
        assertEquals("Vinicius", resultado.getContent().get(0).nome());
        assertEquals("vinicius@exemplo.com", resultado.getContent().get(0).email());
    }

    @Test
    @DisplayName("Deve listar usuarios como admin com filtros opcionais")
    void deveListarUsuariosComoAdminComSucesso() {
        Pageable pageable = PageRequest.of(0, 20);
        Usuario encontrado = Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Maria")
                .sobrenome("Silva")
                .email("maria@exemplo.com")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(Set.of(PapelGlobal.USUARIO))
                .build();

        when(usuarioRepository.buscarComoAdmin("maria", StatusUsuario.ATIVO, PapelGlobal.USUARIO, pageable))
                .thenReturn(new PageImpl<>(List.of(encontrado), pageable, 1));

        Page<PerfilUsuarioResponse> resultado = usuarioService.listarComoAdmin(
                "  maria  ", StatusUsuario.ATIVO, PapelGlobal.USUARIO, pageable);

        assertEquals(1, resultado.getTotalElements());
        assertEquals("maria@exemplo.com", resultado.getContent().get(0).email());
    }

    // ------------------------------------------------- autoedicao de perfil

    @Test
    @DisplayName("atualizarMeuPerfil deve atualizar apenas nome/sobrenome mantendo e-mail, senha e papeis")
    void atualizarMeuPerfilDeveAtualizarApenasDadosBasicos() {
        UUID id = UUID.randomUUID();
        Usuario autenticado = Usuario.builder()
                .id(id)
                .nome("Antigo").sobrenome("Nome")
                .email("eu@exemplo.com").senhaHash("hash-inalterado")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(new HashSet<>(Set.of(PapelGlobal.USUARIO)))
                .build();
        Usuario persistido = Usuario.builder()
                .id(id)
                .nome("Antigo").sobrenome("Nome")
                .email("eu@exemplo.com").senhaHash("hash-inalterado")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(new HashSet<>(Set.of(PapelGlobal.USUARIO)))
                .build();
        when(usuarioRepository.findByIdAndStatusNot(id, StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(persistido));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        PerfilUsuarioResponse atualizado = usuarioService.atualizarMeuPerfil(autenticado,
                new AtualizarMeuPerfilRequest("  Novo  ", "  Sobrenome  "));

        assertEquals("Novo", atualizado.nome());
        assertEquals("Sobrenome", atualizado.sobrenome());
        assertEquals("eu@exemplo.com", atualizado.email());
        assertEquals(Set.of(PapelGlobal.USUARIO), atualizado.papeisGlobais());

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertEquals("hash-inalterado", captor.getValue().getSenhaHash());
    }

    @Test
    @DisplayName("atualizarMeuPerfil deve falhar quando o usuario nao existe ou esta excluido")
    void atualizarMeuPerfilDeveFalharQuandoNaoExiste() {
        Usuario autenticado = Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Qualquer").sobrenome("Um")
                .email("qualquer@exemplo.com").senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .build();
        when(usuarioRepository.findByIdAndStatusNot(any(), any())).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradaException.class, () -> usuarioService.atualizarMeuPerfil(
                autenticado, new AtualizarMeuPerfilRequest("Novo", "Usuario")));
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    // ------------------------------------------------- IAM administrativo (temporario)

    @Test
    @DisplayName("criarComoAdmin deve normalizar e-mail, codificar senha e incluir papel base USUARIO com papeis iniciais")
    void criarComoAdminDeveCriarUsuarioComPapeisIniciais() {
        when(passwordEncoder.encode("SenhaForte123")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        PerfilUsuarioResponse criado = usuarioService.criarComoAdmin(new CriarUsuarioRequest(
                "  Novo  ", "  Usuario  ", "  Novo@Exemplo.COM  ", "SenhaForte123",
                Set.of(PapelGlobal.OPERADOR, PapelGlobal.USUARIO)));

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario salvo = captor.getValue();

        assertEquals("Novo", salvo.getNome());
        assertEquals("Usuario", salvo.getSobrenome());
        assertEquals("novo@exemplo.com", salvo.getEmail());
        assertEquals("hash-bcrypt", salvo.getSenhaHash());
        assertTrue(salvo.getPapeisGlobais().contains(PapelGlobal.USUARIO));
        assertTrue(salvo.getPapeisGlobais().contains(PapelGlobal.OPERADOR));
        assertEquals(2, salvo.getPapeisGlobais().size());
        assertEquals("novo@exemplo.com", criado.email());
    }

    @Test
    @DisplayName("criarComoAdmin sem papeis iniciais deve criar apenas com o papel base USUARIO")
    void criarComoAdminSemPapeisDeveManterApenasUsuarioBase() {
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        usuarioService.criarComoAdmin(new CriarUsuarioRequest(
                "Novo", "Usuario", "novo@exemplo.com", "SenhaForte123", null));

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertEquals(Set.of(PapelGlobal.USUARIO), captor.getValue().getPapeisGlobais());
    }

    @Test
    @DisplayName("criarComoAdmin deve rejeitar e-mail ja cadastrado")
    void criarComoAdminDeveRejeitarEmailDuplicado() {
        when(usuarioRepository.existsByEmailAndStatusNot("duplicado@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(true);

        assertThrows(EmailJaCadastradoException.class, () -> usuarioService.criarComoAdmin(
                new CriarUsuarioRequest("Novo", "Usuario", "Duplicado@exemplo.com", "SenhaForte123", null)));
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("atualizarComoAdmin deve atualizar apenas nome/sobrenome do usuario nao excluido")
    void atualizarComoAdminDeveAtualizarDadosBasicos() {
        UUID usuarioId = UUID.randomUUID();
        Usuario usuario = Usuario.builder()
                .id(usuarioId)
                .nome("Antigo").sobrenome("Nome")
                .email("antigo@exemplo.com").senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(new HashSet<>(Set.of(PapelGlobal.USUARIO)))
                .build();
        when(usuarioRepository.findByIdAndStatusNot(usuarioId, StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        PerfilUsuarioResponse atualizado = usuarioService.atualizarComoAdmin(usuarioId,
                new AtualizarUsuarioRequest("  Novo ", "  Sobrenome  "));

        assertEquals("Novo", atualizado.nome());
        assertEquals("Sobrenome", atualizado.sobrenome());
        assertEquals("antigo@exemplo.com", atualizado.email());
    }

    @Test
    @DisplayName("atualizarComoAdmin deve falhar quando o usuario nao existe ou esta excluido")
    void atualizarComoAdminDeveFalharQuandoNaoExiste() {
        when(usuarioRepository.findByIdAndStatusNot(any(), any())).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradaException.class, () -> usuarioService.atualizarComoAdmin(
                UUID.randomUUID(), new AtualizarUsuarioRequest("Novo", "Usuario")));
    }

    @Test
    @DisplayName("gerenciarPapeisComoAdmin deve substituir papeis mantendo o papel base USUARIO")
    void gerenciarPapeisComoAdminDeveSubstituirPapeis() {
        UUID usuarioId = UUID.randomUUID();
        Usuario usuario = Usuario.builder()
                .id(usuarioId)
                .nome("Admin").sobrenome("Velho")
                .email("admin@exemplo.com").senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(new HashSet<>(Set.of(PapelGlobal.USUARIO, PapelGlobal.OPERADOR, PapelGlobal.SYSADMIN)))
                .build();
        when(usuarioRepository.findByIdAndStatusNot(usuarioId, StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        PerfilUsuarioResponse resultado = usuarioService.gerenciarPapeisComoAdmin(usuarioId,
                new GerenciarPapeisRequest(Set.of(PapelGlobal.AUDITOR)));

        assertEquals(Set.of(PapelGlobal.USUARIO, PapelGlobal.AUDITOR), resultado.papeisGlobais());
    }

    @Test
    @DisplayName("gerenciarPapeisComoAdmin deve falhar quando o usuario nao existe")
    void gerenciarPapeisComoAdminDeveFalharQuandoNaoExiste() {
        when(usuarioRepository.findByIdAndStatusNot(any(), any())).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradaException.class, () -> usuarioService.gerenciarPapeisComoAdmin(
                UUID.randomUUID(), new GerenciarPapeisRequest(Set.of(PapelGlobal.OPERADOR))));
    }
}