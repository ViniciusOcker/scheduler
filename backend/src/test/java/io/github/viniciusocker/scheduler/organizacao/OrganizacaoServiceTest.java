package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos.OrganizacaoDetalheResponse;
import io.github.viniciusocker.scheduler.organizacao.evento.OrganizacaoEvento;
import io.github.viniciusocker.scheduler.organizacao.excecao.OperacaoOrganizacaoInvalidaException;
import io.github.viniciusocker.scheduler.organizacao.excecao.OrganizacaoNaoEncontradaException;
import io.github.viniciusocker.scheduler.organizacao.excecao.PermissaoOrganizacaoNegadaException;
import io.github.viniciusocker.scheduler.punicao.PunicaoService;
import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizacaoServiceTest {

    @Mock
    private OrganizacaoRepository organizacaoRepository;
    @Mock
    private MembroOrganizacaoRepository membroRepository;
    @Mock
    private ConviteOrganizacaoRepository conviteRepository;
    @Mock
    private AuditoriaOrganizacaoRepository auditoriaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PunicaoService punicaoService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private OrganizacaoService organizacaoService;

    private Usuario criarUsuario(UUID id, String email, Set<PapelGlobal> papeis) {
        return Usuario.builder()
                .id(id)
                .nome("Teste")
                .sobrenome("User")
                .email(email)
                .senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(papeis)
                .build();
    }

    @Test
    @DisplayName("Deve criar organizacao vinculando o criador como dono e membro GERENCIA e publicar auditoria")
    void deveCriarOrganizacaoComSucesso() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        when(organizacaoRepository.save(any(Organizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Organizacao org = organizacaoService.criar(dono, "  Clinica Central  ");

        assertEquals("Clinica Central", org.getNome());
        assertEquals(dono, org.getDono());
        verify(membroRepository).save(any(MembroOrganizacao.class));
        verify(eventPublisher).publishEvent(any(OrganizacaoEvento.class));
    }

    @Test
    @DisplayName("Deve impedir que o dono saia da propria organizacao")
    void deveImpedirDonoDeSair() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica")
                .dono(dono)
                .status(StatusOrganizacao.ATIVA)
                .build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));

        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.sair(org.getId(), dono));
    }

    @Test
    @DisplayName("Deve transferir posse exigindo senha correta do dono atual")
    void deveTransferirPosseComSenhaValida() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario novoDono = criarUsuario(UUID.randomUUID(), "novo@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica")
                .dono(dono)
                .status(StatusOrganizacao.ATIVA)
                .build();
        MembroOrganizacao membroNovo = MembroOrganizacao.builder()
                .id(UUID.randomUUID())
                .organizacao(org)
                .usuario(novoDono)
                .papel(PapelOrganizacao.SECRETARIA)
                .build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(passwordEncoder.matches("SenhaCorreta", "hash")).thenReturn(true);
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), novoDono.getId()))
                .thenReturn(Optional.of(membroNovo));
        when(organizacaoRepository.save(any(Organizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Organizacao atualizada = organizacaoService.transferirPosse(org.getId(), dono, novoDono.getId(), "SenhaCorreta");

        assertEquals(novoDono, atualizada.getDono());
        assertEquals(PapelOrganizacao.GERENCIA, membroNovo.getPapel());
        verify(eventPublisher).publishEvent(any(OrganizacaoEvento.class));
    }

    @Test
    @DisplayName("Deve impedir exclusao logica pelo dono quando senha for invalida")
    void deveImpedirExclusaoComSenhaInvalida() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica")
                .dono(dono)
                .status(StatusOrganizacao.ATIVA)
                .build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(passwordEncoder.matches("Errada", "hash")).thenReturn(false);

        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> organizacaoService.excluirLogicamente(org.getId(), dono, "Errada"));
    }

    @Test
    @DisplayName("Deve permitir que SYSADMIN ou OPERADOR restaure organizacao excluida dentro da janela de 30 dias")
    void devePermitirAdminRestaurarOrganizacao() {
        Usuario admin = criarUsuario(UUID.randomUUID(), "admin@exemplo.com", Set.of(PapelGlobal.SYSADMIN));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica")
                .dono(criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO)))
                .status(StatusOrganizacao.EXCLUIDA)
                .excluidaEm(Instant.now().minus(5, ChronoUnit.DAYS))
                .exclusaoFisicaPrevistaPara(Instant.now().plus(25, ChronoUnit.DAYS))
                .build();

        when(organizacaoRepository.findById(org.getId())).thenReturn(Optional.of(org));
        when(organizacaoRepository.save(any(Organizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Organizacao restaurada = organizacaoService.restaurarComoAdmin(org.getId(), admin);

        assertEquals(StatusOrganizacao.ATIVA, restaurada.getStatus());
        verify(eventPublisher).publishEvent(any(OrganizacaoEvento.class));
    }

    @Test
    @DisplayName("Deve alterar nome da organizacao quando ator for o dono e validar nome curto ou nulo")
    void deveAlterarNomeEValidarNome() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica Antiga")
                .dono(dono)
                .status(StatusOrganizacao.ATIVA)
                .build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(organizacaoRepository.save(any(Organizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Organizacao alterada = organizacaoService.alterarNome(org.getId(), dono, "  Clinica Nova  ");
        assertEquals("Clinica Nova", alterada.getNome());
        verify(eventPublisher).publishEvent(any(OrganizacaoEvento.class));

        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.criar(dono, null));
    }

    @Test
    @DisplayName("Renomeacao pela administracao global deve renomear sem verificacao de dono e publicar auditoria")
    void renomearComoAdminDeveRenomearEPublicarAuditoria() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario admin = criarUsuario(UUID.randomUUID(), "admin@exemplo.com",
                Set.of(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica Antiga")
                .dono(dono)
                .status(StatusOrganizacao.ATIVA)
                .build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(organizacaoRepository.save(any(Organizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Organizacao renomeada = organizacaoService.renomearComoAdmin(org.getId(), "  Clinica Rebatizada  ", admin);

        assertEquals("Clinica Rebatizada", renomeada.getNome());
        verify(eventPublisher).publishEvent(any(OrganizacaoEvento.class));
    }

    @Test
    @DisplayName("Renomeacao pela administracao global deve validar nome nulo e organizar inexistente/excluida")
    void renomearComoAdminDeveValidarNomeEExistencia() {
        // Observacao: o limite de tamanho (2..150) e validado no DTO
        // (RenomearOrganizacaoAdminRequest @Size); o servico rejeita nome nulo.
        Usuario admin = criarUsuario(UUID.randomUUID(), "admin@exemplo.com",
                Set.of(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN));

        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica")
                .dono(criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO)))
                .status(StatusOrganizacao.ATIVA)
                .build();
        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));

        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.renomearComoAdmin(org.getId(), null, admin));

        when(organizacaoRepository.findByIdAndStatusNot(any(), any())).thenReturn(Optional.empty());
        assertThrows(OrganizacaoNaoEncontradaException.class,
                () -> organizacaoService.renomearComoAdmin(UUID.randomUUID(), "Clinica Nova", admin));
    }

    @Test
    @DisplayName("Deve validar regras de envio de convite (papel nulo, ja membro, convite pendente e gerencia)")
    void deveValidarRegrasDeEnvioDeConvite() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario gerencia = criarUsuario(UUID.randomUUID(), "gerente@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario secretaria = criarUsuario(UUID.randomUUID(), "sec@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario estranho = criarUsuario(UUID.randomUUID(), "estranho@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario jaMembro = criarUsuario(UUID.randomUUID(), "membro@exemplo.com", Set.of(PapelGlobal.USUARIO));

        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica")
                .dono(dono)
                .status(StatusOrganizacao.ATIVA)
                .build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));

        // Papel nulo
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.enviarConvite(org.getId(), dono, "novo@exemplo.com", null));

        // Usuario estranho (nao membro)
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), estranho.getId()))
                .thenReturn(Optional.empty());
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> organizacaoService.enviarConvite(org.getId(), estranho, "novo@exemplo.com", PapelOrganizacao.ATENDENTE));

        // Usuario secretaria (nao gerencia)
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), secretaria.getId()))
                .thenReturn(Optional.of(MembroOrganizacao.builder().papel(PapelOrganizacao.SECRETARIA).build()));
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> organizacaoService.enviarConvite(org.getId(), secretaria, "novo@exemplo.com", PapelOrganizacao.ATENDENTE));

        // Gerencia tentando convidar quem ja e membro
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), gerencia.getId()))
                .thenReturn(Optional.of(MembroOrganizacao.builder().papel(PapelOrganizacao.GERENCIA).build()));
        when(usuarioRepository.findByEmailAndStatusNot("membro@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.of(jaMembro));
        when(membroRepository.existsByOrganizacaoIdAndUsuarioId(org.getId(), jaMembro.getId()))
                .thenReturn(true);
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.enviarConvite(org.getId(), gerencia, "membro@exemplo.com", PapelOrganizacao.ATENDENTE));

        // Convite pendente duplicado
        when(usuarioRepository.findByEmailAndStatusNot("dup@exemplo.com", StatusUsuario.EXCLUIDO))
                .thenReturn(Optional.empty());
        when(conviteRepository.existsByOrganizacaoIdAndEmailConvidadoAndStatus(org.getId(), "dup@exemplo.com", StatusConvite.PENDENTE))
                .thenReturn(true);
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.enviarConvite(org.getId(), gerencia, "dup@exemplo.com", PapelOrganizacao.ATENDENTE));
    }

    @Test
    @DisplayName("Deve validar cenarios de aceitar e recusar convite")
    void deveValidarAceitarERecusarConvite() {
        Usuario ator = criarUsuario(UUID.randomUUID(), "conv@exemplo.com", Set.of(PapelGlobal.USUARIO));
        UUID conviteId = UUID.randomUUID();
        Organizacao orgAtiva = Organizacao.builder().id(UUID.randomUUID()).nome("Ativa").status(StatusOrganizacao.ATIVA).build();
        Organizacao orgExcluida = Organizacao.builder().id(UUID.randomUUID()).nome("Excluida").status(StatusOrganizacao.EXCLUIDA).build();

        // Convite nao encontrado
        when(conviteRepository.findById(conviteId)).thenReturn(Optional.empty());
        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.aceitarConvite(conviteId, ator));

        // E-mail diferente
        ConviteOrganizacao outroEmail = ConviteOrganizacao.builder()
                .id(conviteId).organizacao(orgAtiva).emailConvidado("outro@exemplo.com")
                .status(StatusConvite.PENDENTE).expiraEm(Instant.now().plus(1, ChronoUnit.DAYS)).build();
        when(conviteRepository.findById(conviteId)).thenReturn(Optional.of(outroEmail));
        assertThrows(PermissaoOrganizacaoNegadaException.class, () -> organizacaoService.aceitarConvite(conviteId, ator));

        // Status diferente de PENDENTE
        ConviteOrganizacao jaAceito = ConviteOrganizacao.builder()
                .id(conviteId).organizacao(orgAtiva).emailConvidado("conv@exemplo.com")
                .status(StatusConvite.ACEITO).expiraEm(Instant.now().plus(1, ChronoUnit.DAYS)).build();
        when(conviteRepository.findById(conviteId)).thenReturn(Optional.of(jaAceito));
        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.aceitarConvite(conviteId, ator));

        // Convite expirado
        ConviteOrganizacao expirado = ConviteOrganizacao.builder()
                .id(conviteId).organizacao(orgAtiva).emailConvidado("conv@exemplo.com")
                .status(StatusConvite.PENDENTE).expiraEm(Instant.now().minus(1, ChronoUnit.MINUTES)).build();
        when(conviteRepository.findById(conviteId)).thenReturn(Optional.of(expirado));
        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.aceitarConvite(conviteId, ator));
        assertEquals(StatusConvite.EXPIRADO, expirado.getStatus());

        // Organizacao inativa ao aceitar
        ConviteOrganizacao orgInativa = ConviteOrganizacao.builder()
                .id(conviteId).organizacao(orgExcluida).emailConvidado("conv@exemplo.com")
                .status(StatusConvite.PENDENTE).expiraEm(Instant.now().plus(1, ChronoUnit.DAYS)).build();
        when(conviteRepository.findById(conviteId)).thenReturn(Optional.of(orgInativa));
        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.aceitarConvite(conviteId, ator));

        // Ja e membro ao aceitar
        ConviteOrganizacao valido = ConviteOrganizacao.builder()
                .id(conviteId).organizacao(orgAtiva).emailConvidado("conv@exemplo.com")
                .papel(PapelOrganizacao.SECRETARIA).status(StatusConvite.PENDENTE)
                .expiraEm(Instant.now().plus(1, ChronoUnit.DAYS)).build();
        when(conviteRepository.findById(conviteId)).thenReturn(Optional.of(valido));
        when(membroRepository.existsByOrganizacaoIdAndUsuarioId(orgAtiva.getId(), ator.getId())).thenReturn(true);
        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.aceitarConvite(conviteId, ator));

        // Recusar convite valido
        organizacaoService.recusarConvite(conviteId, ator);
        assertEquals(StatusConvite.RECUSADO, valido.getStatus());
        verify(conviteRepository).save(same(valido));
    }

    @Test
    @DisplayName("Deve permitir membro sair e impedir quem nao e membro de sair")
    void deveValidarSaidaDeMembro() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario membroUser = criarUsuario(UUID.randomUUID(), "membro@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario naoMembro = criarUsuario(UUID.randomUUID(), "fora@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica").dono(dono).status(StatusOrganizacao.ATIVA).build();
        MembroOrganizacao membro = MembroOrganizacao.builder().organizacao(org).usuario(membroUser).build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), naoMembro.getId()))
                .thenReturn(Optional.empty());
        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.sair(org.getId(), naoMembro));

        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), membroUser.getId()))
                .thenReturn(Optional.of(membro));
        organizacaoService.sair(org.getId(), membroUser);
        verify(membroRepository).delete(membro);
    }

    @Test
    @DisplayName("Deve validar cenarios de erro em transferirPosse e senha nula")
    void deveValidarErrosTransferirPosse() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario outro = criarUsuario(UUID.randomUUID(), "outro@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario excluido = Usuario.builder().id(UUID.randomUUID()).email("ex@exemplo.com").status(StatusUsuario.EXCLUIDO).build();
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica").dono(dono).status(StatusOrganizacao.ATIVA).build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));

        // Nao dono
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> organizacaoService.transferirPosse(org.getId(), outro, outro.getId(), "Senha"));

        // Senha nula
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> organizacaoService.transferirPosse(org.getId(), dono, outro.getId(), null));

        // Transferir para si mesmo
        when(passwordEncoder.matches("SenhaCorreta", "hash")).thenReturn(true);
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.transferirPosse(org.getId(), dono, dono.getId(), "SenhaCorreta"));

        // Novo dono nao e membro
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), outro.getId()))
                .thenReturn(Optional.empty());
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.transferirPosse(org.getId(), dono, outro.getId(), "SenhaCorreta"));

        // Novo dono excluido
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), excluido.getId()))
                .thenReturn(Optional.of(MembroOrganizacao.builder().usuario(excluido).build()));
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.transferirPosse(org.getId(), dono, excluido.getId(), "SenhaCorreta"));
    }

    @Test
    @DisplayName("Deve validar permissoes e erros em restaurarComoAdmin, listarAuditoria, listarTodasComoAdmin e listarMinhasOrganizacoes")
    void deveValidarConsultasERestauracaoAdmin() {
        Usuario comum = criarUsuario(UUID.randomUUID(), "comum@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario auditor = criarUsuario(UUID.randomUUID(), "auditor@exemplo.com", Set.of(PapelGlobal.AUDITOR));
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        UUID orgId = UUID.randomUUID();

        // restaurarComoAdmin nao encontrada
        Usuario admin = criarUsuario(UUID.randomUUID(), "admin@exemplo.com", Set.of(PapelGlobal.SYSADMIN));
        when(organizacaoRepository.findById(orgId)).thenReturn(Optional.empty());
        assertThrows(OrganizacaoNaoEncontradaException.class, () -> organizacaoService.restaurarComoAdmin(orgId, admin));

        // restaurarComoAdmin org ativa
        Organizacao orgAtiva = Organizacao.builder().id(orgId).dono(dono).status(StatusOrganizacao.ATIVA).build();
        when(organizacaoRepository.findById(orgId)).thenReturn(Optional.of(orgAtiva));
        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.restaurarComoAdmin(orgId, admin));

        // restaurarComoAdmin prazo expirado
        Organizacao orgExpirada = Organizacao.builder()
                .id(orgId).dono(dono).status(StatusOrganizacao.EXCLUIDA)
                .exclusaoFisicaPrevistaPara(Instant.now().minus(1, ChronoUnit.DAYS)).build();
        when(organizacaoRepository.findById(orgId)).thenReturn(Optional.of(orgExpirada));
        assertThrows(OperacaoOrganizacaoInvalidaException.class, () -> organizacaoService.restaurarComoAdmin(orgId, admin));

        // listarAuditoria org nao encontrada
        UUID idInexistente = UUID.randomUUID();
        when(organizacaoRepository.findById(idInexistente)).thenReturn(Optional.empty());
        assertThrows(OrganizacaoNaoEncontradaException.class, () -> organizacaoService.listarAuditoria(idInexistente, admin));

        // listarAuditoria como auditor global
        when(auditoriaRepository.findByOrganizacaoIdOrderByCriadoEmDesc(orgId)).thenReturn(List.of());
        assertTrue(organizacaoService.listarAuditoria(orgId, auditor).isEmpty());

        // listarAuditoria como dono (nao auditor global)
        assertTrue(organizacaoService.listarAuditoria(orgId, dono).isEmpty());

        Pageable pageable = PageRequest.of(0, 20);
        // listarTodasComoAdmin (autorizacao por papel e responsabilidade do SecurityConfig)
        when(organizacaoRepository.buscarTodasComFiltros("cli", StatusOrganizacao.ATIVA, pageable))
                .thenReturn(new PageImpl<>(List.of(orgAtiva), pageable, 1));
        assertEquals(1, organizacaoService.listarTodasComoAdmin("  cli  ", StatusOrganizacao.ATIVA, pageable).getTotalElements());

        // listarMinhasOrganizacoes
        when(membroRepository.buscarMinhasOrganizacoes(comum.getId(), StatusOrganizacao.ATIVA, null, null, pageable))
                .thenReturn(Page.empty(pageable));
        assertTrue(organizacaoService.listarMinhasOrganizacoes(comum, "   ", null, pageable).isEmpty());

        when(membroRepository.buscarMinhasOrganizacoes(comum.getId(), StatusOrganizacao.ATIVA, "clinica", PapelOrganizacao.GERENCIA, pageable))
                .thenReturn(Page.empty(pageable));
        assertTrue(organizacaoService.listarMinhasOrganizacoes(comum, "  clinica  ", PapelOrganizacao.GERENCIA, pageable).isEmpty());

        // Cobre nomeFiltro com null e em branco em listarTodasComoAdmin
        when(organizacaoRepository.buscarTodasComFiltros(null, StatusOrganizacao.ATIVA, pageable))
                .thenReturn(new PageImpl<>(List.of(orgAtiva), pageable, 1));
        assertEquals(1, organizacaoService.listarTodasComoAdmin(null, StatusOrganizacao.ATIVA, pageable).getTotalElements());
        assertEquals(1, organizacaoService.listarTodasComoAdmin("   ", StatusOrganizacao.ATIVA, pageable).getTotalElements());

// Cobre termo == null em normalizarTermo (via listarMinhasOrganizacoes)
        assertTrue(organizacaoService.listarMinhasOrganizacoes(comum, null, null, pageable).isEmpty());
    }

    @Test
    @DisplayName("Deve lancar OrganizacaoNaoEncontradaException ao buscar organizacao inexistente ou excluida")
    void deveLancarQuandoOrganizacaoNaoEncontrada() {
        UUID id = UUID.randomUUID();
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        when(organizacaoRepository.findByIdAndStatusNot(id, StatusOrganizacao.EXCLUIDA)).thenReturn(Optional.empty());

        assertThrows(OrganizacaoNaoEncontradaException.class, () -> organizacaoService.sair(id, dono));
    }

    @Test
    @DisplayName("Deve restaurar organizacao excluida quando exclusaoFisicaPrevistaPara for nula")
    void devePermitirAdminRestaurarOrganizacaoSemDataDePurga() {
        Usuario admin = criarUsuario(UUID.randomUUID(), "admin@exemplo.com", Set.of(PapelGlobal.SYSADMIN));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica")
                .dono(criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO)))
                .status(StatusOrganizacao.EXCLUIDA)
                .excluidaEm(Instant.now().minus(5, ChronoUnit.DAYS))
                .exclusaoFisicaPrevistaPara(null)
                .build();

        when(organizacaoRepository.findById(org.getId())).thenReturn(Optional.of(org));
        when(organizacaoRepository.save(any(Organizacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Organizacao restaurada = organizacaoService.restaurarComoAdmin(org.getId(), admin);

        assertEquals(StatusOrganizacao.ATIVA, restaurada.getStatus());
        verify(eventPublisher).publishEvent(any(OrganizacaoEvento.class));
    }

    @Test
    @DisplayName("Deve buscar detalhes da organizacao para membro e negar acesso para nao membro")
    void deveBuscarDetalhesDaOrganizacao() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario estranho = criarUsuario(UUID.randomUUID(), "estranho@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica").dono(dono).status(StatusOrganizacao.ATIVA).build();
        MembroOrganizacao membro = MembroOrganizacao.builder()
                .organizacao(org).usuario(dono).papel(PapelOrganizacao.GERENCIA).build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), estranho.getId()))
                .thenReturn(Optional.empty());
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> organizacaoService.buscarDetalhes(org.getId(), estranho));

        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), dono.getId()))
                .thenReturn(Optional.of(membro));
        OrganizacaoDetalheResponse detalhe = organizacaoService.buscarDetalhes(org.getId(), dono);

        assertEquals(org.getId(), detalhe.id());
        assertEquals(PapelOrganizacao.GERENCIA, detalhe.meuPapel());
        assertTrue(detalhe.ehDono());
    }

    @Test
    @DisplayName("Deve listar membros para membro ou auditor global e negar para estranho")
    void deveListarMembrosComControleDeAcesso() {
        Pageable pageable = PageRequest.of(0, 20);
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario auditor = criarUsuario(UUID.randomUUID(), "auditor@exemplo.com", Set.of(PapelGlobal.AUDITOR));
        Usuario estranho = criarUsuario(UUID.randomUUID(), "estranho@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica").dono(dono).status(StatusOrganizacao.ATIVA).build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(membroRepository.existsByOrganizacaoIdAndUsuarioId(org.getId(), estranho.getId())).thenReturn(false);
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> organizacaoService.listarMembros(org.getId(), estranho, null, null, pageable));

        when(membroRepository.existsByOrganizacaoIdAndUsuarioId(org.getId(), auditor.getId())).thenReturn(false);
        when(membroRepository.buscarMembrosDaOrganizacao(org.getId(), "ana", PapelOrganizacao.SECRETARIA, pageable))
                .thenReturn(Page.empty(pageable));
        assertTrue(organizacaoService.listarMembros(org.getId(), auditor, "  ana  ", PapelOrganizacao.SECRETARIA, pageable).isEmpty());
    }

    @Test
    @DisplayName("Deve validar alteracao de papel de membro")
    void deveValidarAlteracaoDePapelDeMembro() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario userMembro = criarUsuario(UUID.randomUUID(), "membro@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica").dono(dono).status(StatusOrganizacao.ATIVA).build();
        MembroOrganizacao membro = MembroOrganizacao.builder()
                .organizacao(org).usuario(userMembro).papel(PapelOrganizacao.ATENDENTE).build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));

        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.alterarPapelMembro(org.getId(), userMembro.getId(), null, dono));
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.alterarPapelMembro(org.getId(), dono.getId(), PapelOrganizacao.ATENDENTE, dono));

        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), userMembro.getId()))
                .thenReturn(Optional.empty());
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.alterarPapelMembro(org.getId(), userMembro.getId(), PapelOrganizacao.GERENCIA, dono));

        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), userMembro.getId()))
                .thenReturn(Optional.of(membro));
        when(membroRepository.save(membro)).thenReturn(membro);

        MembroOrganizacao atualizado = organizacaoService.alterarPapelMembro(
                org.getId(), userMembro.getId(), PapelOrganizacao.SECRETARIA, dono);
        assertEquals(PapelOrganizacao.SECRETARIA, atualizado.getPapel());
        verify(eventPublisher).publishEvent(any(OrganizacaoEvento.class));
    }

    @Test
    @DisplayName("Deve validar remocao de membro")
    void deveValidarRemocaoDeMembro() {
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario gerencia = criarUsuario(UUID.randomUUID(), "gerente@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario alvo = criarUsuario(UUID.randomUUID(), "alvo@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica").dono(dono).status(StatusOrganizacao.ATIVA).build();
        MembroOrganizacao membroAlvo = MembroOrganizacao.builder()
                .organizacao(org).usuario(alvo).papel(PapelOrganizacao.ATENDENTE).build();

        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), gerencia.getId()))
                .thenReturn(Optional.of(MembroOrganizacao.builder().organizacao(org).usuario(gerencia).papel(PapelOrganizacao.GERENCIA).build()));

        // Nao pode remover o dono
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.removerMembro(org.getId(), dono.getId(), gerencia));
        // Nao pode remover a si mesmo
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.removerMembro(org.getId(), gerencia.getId(), gerencia));

        // Membro nao encontrado
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), alvo.getId()))
                .thenReturn(Optional.empty());
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.removerMembro(org.getId(), alvo.getId(), gerencia));

        // Remocao valida
        when(membroRepository.findByOrganizacaoIdAndUsuarioId(org.getId(), alvo.getId()))
                .thenReturn(Optional.of(membroAlvo));
        organizacaoService.removerMembro(org.getId(), alvo.getId(), gerencia);
        verify(membroRepository).delete(membroAlvo);
    }

    @Test
    @DisplayName("Deve validar listagem de convites (meus e da organizacao) e cancelamento de convite")
    void deveValidarListagemECancelamentoDeConvites() {
        Pageable pageable = PageRequest.of(0, 20);
        Usuario dono = criarUsuario(UUID.randomUUID(), "dono@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Usuario conv = criarUsuario(UUID.randomUUID(), "conv@exemplo.com", Set.of(PapelGlobal.USUARIO));
        Organizacao org = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica").dono(dono).status(StatusOrganizacao.ATIVA).build();
        Organizacao outraOrg = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Outra").dono(dono).status(StatusOrganizacao.ATIVA).build();

        // Meus convites pendentes
        ConviteOrganizacao pendente = ConviteOrganizacao.builder()
                .id(UUID.randomUUID()).organizacao(org).emailConvidado("conv@exemplo.com")
                .status(StatusConvite.PENDENTE).build();
        when(conviteRepository.findByEmailConvidadoAndStatusAndOrganizacaoStatus(
                "conv@exemplo.com", StatusConvite.PENDENTE, StatusOrganizacao.ATIVA))
                .thenReturn(List.of(pendente));
        assertEquals(1, organizacaoService.listarMeusConvitesPendentes(conv).size());

        // Convites da organizacao
        when(organizacaoRepository.findByIdAndStatusNot(org.getId(), StatusOrganizacao.EXCLUIDA))
                .thenReturn(Optional.of(org));
        when(conviteRepository.buscarPorOrganizacaoEStatus(org.getId(), StatusConvite.PENDENTE, pageable))
                .thenReturn(new PageImpl<>(List.of(pendente), pageable, 1));
        assertEquals(1, organizacaoService.listarConvitesDaOrganizacao(org.getId(), dono, StatusConvite.PENDENTE, pageable).getTotalElements());

        // Cancelar: convite nao encontrado
        UUID idInexistente = UUID.randomUUID();
        when(conviteRepository.findById(idInexistente)).thenReturn(Optional.empty());
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.cancelarConvite(org.getId(), idInexistente, dono));

        // Cancelar: pertence a outra organizacao
        ConviteOrganizacao deOutraOrg = ConviteOrganizacao.builder()
                .id(UUID.randomUUID()).organizacao(outraOrg).status(StatusConvite.PENDENTE).build();
        when(conviteRepository.findById(deOutraOrg.getId())).thenReturn(Optional.of(deOutraOrg));
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.cancelarConvite(org.getId(), deOutraOrg.getId(), dono));

        // Cancelar: status diferente de PENDENTE
        ConviteOrganizacao jaAceito = ConviteOrganizacao.builder()
                .id(UUID.randomUUID()).organizacao(org).status(StatusConvite.ACEITO).build();
        when(conviteRepository.findById(jaAceito.getId())).thenReturn(Optional.of(jaAceito));
        assertThrows(OperacaoOrganizacaoInvalidaException.class,
                () -> organizacaoService.cancelarConvite(org.getId(), jaAceito.getId(), dono));

        // Cancelar valido
        when(conviteRepository.findById(pendente.getId())).thenReturn(Optional.of(pendente));
        organizacaoService.cancelarConvite(org.getId(), pendente.getId(), dono);
        assertEquals(StatusConvite.CANCELADO, pendente.getStatus());
        verify(conviteRepository).save(pendente);
    }
}