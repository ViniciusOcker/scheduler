package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.notificacao.NotificacaoService;
import io.github.viniciusocker.scheduler.notificacao.TipoNotificacao;
import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.StatusOrganizacao;
import io.github.viniciusocker.scheduler.punicao.excecao.AlvoPunidoException;
import io.github.viniciusocker.scheduler.punicao.excecao.PunicaoInvalidaException;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PunicaoServiceTest {

    @Mock
    private PunicaoRepository punicaoRepository;

    @Mock
    private OrganizacaoRepository organizacaoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private NotificacaoService notificacaoService;

    @Mock
    private AuditoriaLogService auditoriaLog;

    @InjectMocks
    private PunicaoService punicaoService;

    @Test
    @DisplayName("Aplicar/revogar/perdoar punicao gera evento de auditoria via log com ator e alvo")
    void acoesDePunicaoDevemGerarAuditoria() {
        UUID alvoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));

        Punicao aplicada = punicaoService.aplicar(
                TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA, null, "Uso inadequado", adminId, null
        );

        // Revogacao exige punicao revogavel (nao advertencia): aplica uma LIMITACAO
        // com restricao valida para alvo USUARIO
        Punicao limitacao = punicaoService.aplicar(
                TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.LIMITACAO,
                RestricaoFuncional.ACEITAR_CONVITES, "Spam", adminId, Instant.now().plus(1, ChronoUnit.DAYS)
        );
        when(punicaoRepository.findById(limitacao.getId())).thenReturn(Optional.of(limitacao));

        punicaoService.revogar(limitacao.getId(), adminId, "Aplicada por engano");

        // Um unico verify ao final: 2 aplicacoes (advertencia + limitacao) + 1 revogacao
        ArgumentCaptor<EventoAuditoria> captor = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(auditoriaLog, times(3)).registrar(captor.capture());

        EventoAuditoria advertencia = captor.getAllValues().get(0);
        assertEquals(EventosAuditoria.PUNICAO_APLICADA, advertencia.eventType());
        assertEquals(adminId, advertencia.actorUuid());
        assertEquals(alvoId, advertencia.targetUuid());

        EventoAuditoria auditoriaLimitacao = captor.getAllValues().get(1);
        assertEquals(EventosAuditoria.PUNICAO_APLICADA, auditoriaLimitacao.eventType());

        EventoAuditoria revogada = captor.getAllValues().get(2);
        assertEquals(EventosAuditoria.PUNICAO_REVOGADA, revogada.eventType());
        assertEquals(alvoId, revogada.targetUuid());
        assertNotNull(aplicada);
    }

    @Test
    @DisplayName("Deve aplicar advertencia sem data de expiracao e sem bloquear escrita")
    void deveAplicarAdvertenciaComSucesso() {
        UUID alvoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));

        Punicao punicao = punicaoService.aplicar(
                TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA, null, "Uso inadequado", adminId, null
        );

        assertEquals(TipoPunicao.ADVERTENCIA, punicao.getTipo());
        assertNull(punicao.getExpiraEm());
        assertTrue(punicao.isAtiva());

        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, alvoId))
                .thenReturn(List.of(punicao));
        assertDoesNotThrow(() -> punicaoService.validarPermissaoEscrita(TipoAlvoPunicao.USUARIO, alvoId));
    }

    @Test
    @DisplayName("Deve aplicar limitacao pontual e bloquear apenas a restricao correspondente enquanto vigente")
    void deveAplicarEValidarLimitacaoPontual() {
        UUID alvoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Instant futuro = Instant.now().plus(2, ChronoUnit.DAYS);
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));

        Punicao limitacao = punicaoService.aplicar(
                TipoAlvoPunicao.USUARIO,
                alvoId,
                TipoPunicao.LIMITACAO,
                RestricaoFuncional.CRIAR_ORGANIZACAO,
                "Criacao excessiva de organizacoes",
                adminId,
                futuro
        );

        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, alvoId))
                .thenReturn(List.of(limitacao));

        // Escrita geral e outra restricao continuam liberadas
        assertDoesNotThrow(() -> punicaoService.validarPermissaoEscrita(TipoAlvoPunicao.USUARIO, alvoId));
        assertDoesNotThrow(() -> punicaoService.validarRestricao(
                TipoAlvoPunicao.USUARIO, alvoId, RestricaoFuncional.ACEITAR_CONVITES));

        // Restricao especifica e bloqueada
        assertThrows(AlvoPunidoException.class, () -> punicaoService.validarRestricao(
                TipoAlvoPunicao.USUARIO, alvoId, RestricaoFuncional.CRIAR_ORGANIZACAO));
    }

    @Test
    @DisplayName("Deve promover terceiro strike de bloqueio temporario para BLOQUEIO_PERMANENTE")
    void devePromoverTerceiroStrikeParaBloqueioPermanente() {
        UUID orgId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Instant futuro = Instant.now().plus(7, ChronoUnit.DAYS);

        when(punicaoRepository.countByTipoAlvoAndAlvoIdAndTipoIn(eq(TipoAlvoPunicao.ORGANIZACAO), eq(orgId), any()))
                .thenReturn(2L);
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));

        Punicao resultado = punicaoService.aplicar(
                TipoAlvoPunicao.ORGANIZACAO, orgId, TipoPunicao.BLOQUEIO_TEMPORARIO, null, "Terceira reincidencia", adminId, futuro
        );

        assertEquals(TipoPunicao.BLOQUEIO_PERMANENTE, resultado.getTipo());
        assertNull(resultado.getExpiraEm());
    }

    @Test
    @DisplayName("Deve bloquear escrita durante bloqueio temporario vigente e liberar apos expiracao")
    void deveBloquearEscritaDuranteBloqueioTemporarioELiberarDepois() {
        UUID orgId = UUID.randomUUID();
        Punicao bloqueioVigente = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.ORGANIZACAO)
                .alvoId(orgId)
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO)
                .motivo("Violacao termos")
                .aplicadoPorId(UUID.randomUUID())
                .expiraEm(Instant.now().plus(1, ChronoUnit.HOURS))
                .ativa(true)
                .build();

        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.ORGANIZACAO, orgId))
                .thenReturn(List.of(bloqueioVigente));

        assertThrows(AlvoPunidoException.class, () -> punicaoService.validarPermissaoEscrita(TipoAlvoPunicao.ORGANIZACAO, orgId));

        Punicao bloqueioExpirado = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.ORGANIZACAO)
                .alvoId(orgId)
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO)
                .motivo("Violacao antiga")
                .aplicadoPorId(UUID.randomUUID())
                .expiraEm(Instant.now().minus(1, ChronoUnit.MINUTES))
                .ativa(true)
                .build();

        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.ORGANIZACAO, orgId))
                .thenReturn(List.of(bloqueioExpirado));

        assertDoesNotThrow(() -> punicaoService.validarPermissaoEscrita(TipoAlvoPunicao.ORGANIZACAO, orgId));
    }

    @Test
    @DisplayName("Deve validar combinacoes invalidas de parametros na aplicacao de punicao")
    void deveValidarParametrosInvalidos() {
        UUID alvoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Instant futuro = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant passado = Instant.now().minus(1, ChronoUnit.HOURS);

        // Motivo vazio
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA, null, "  ", adminId, null));

        // Limitacao sem restricao ou sem expiracao
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.LIMITACAO, null, "Motivo", adminId, futuro));
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.LIMITACAO, RestricaoFuncional.CRIAR_ORGANIZACAO, "Motivo", adminId, passado));

        // Advertencia com restricao ou expiracao
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA, RestricaoFuncional.CRIAR_ORGANIZACAO, "Motivo", adminId, null));
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA, null, "Motivo", adminId, futuro));
    }

    @Test
    @DisplayName("Deve revogar punicao ativa e impedir segunda revogacao")
    void deveRevogarPunicaoAtiva() {
        UUID punicaoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Punicao punicao = Punicao.builder()
                .id(punicaoId)
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.BLOQUEIO_PERMANENTE)
                .motivo("Erro analise")
                .aplicadoPorId(adminId)
                .ativa(true)
                .build();

        when(punicaoRepository.findById(punicaoId)).thenReturn(Optional.of(punicao));
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));

        Punicao revogada = punicaoService.revogar(punicaoId, adminId, "Recurso aceito");

        assertFalse(revogada.isAtiva());
        assertNotNull(revogada.getRevogadaEm());
        assertEquals("Recurso aceito", revogada.getMotivoRevogacao());

        assertThrows(PunicaoInvalidaException.class, () -> punicaoService.revogar(punicaoId, adminId, "Tentativa 2"));
    }

    @Test
    @DisplayName("Deve rejeitar limitacao quando a restricao nao for compativel com o tipo de alvo")
    void deveRejeitarLimitacaoIncompativelComAlvo() {
        UUID orgId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Instant futuro = Instant.now().plus(1, ChronoUnit.DAYS);

        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(
                        TipoAlvoPunicao.ORGANIZACAO,
                        orgId,
                        TipoPunicao.LIMITACAO,
                        RestricaoFuncional.CRIAR_ORGANIZACAO,
                        "Tentativa incompativel",
                        adminId,
                        futuro
                ));
    }

    @Test
    @DisplayName("Deve validar motivo nulo na aplicacao e na revogacao, alem de punicao inexistente")
    void deveValidarMotivoNuloEPunicaoInexistente() {
        UUID alvoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID idInexistente = UUID.randomUUID();

        // Motivo nulo ao aplicar
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA, null, null, adminId, null));

        // Motivo nulo ou em branco ao revogar
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.revogar(idInexistente, adminId, null));
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.revogar(idInexistente, adminId, "   "));

        // Punicao nao encontrada ao revogar
        when(punicaoRepository.findById(idInexistente)).thenReturn(Optional.empty());
        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.revogar(idInexistente, adminId, "Motivo valido"));
    }

    @Test
    @DisplayName("Deve aplicar bloqueio temporario quando ainda nao atingir limite de strikes")
    void deveAplicarBloqueioTemporarioAbaixoDoLimiteDeStrikes() {
        UUID orgId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Instant futuro = Instant.now().plus(7, ChronoUnit.DAYS);

        when(punicaoRepository.countByTipoAlvoAndAlvoIdAndTipoIn(eq(TipoAlvoPunicao.ORGANIZACAO), eq(orgId), any()))
                .thenReturn(0L);
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));

        Punicao resultado = punicaoService.aplicar(
                TipoAlvoPunicao.ORGANIZACAO, orgId, TipoPunicao.BLOQUEIO_TEMPORARIO, null, "Primeiro strike", adminId, futuro
        );

        assertEquals(TipoPunicao.BLOQUEIO_TEMPORARIO, resultado.getTipo());
        assertEquals(futuro, resultado.getExpiraEm());
    }

    @Test
    @DisplayName("Deve rejeitar bloqueio permanente com expiracao e limitacao com expiracao nula")
    void deveRejeitarExpiracaoInvalidaParaBloqueioPermanenteELimitacao() {
        UUID alvoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Instant futuro = Instant.now().plus(1, ChronoUnit.DAYS);

        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.BLOQUEIO_PERMANENTE, null, "Motivo", adminId, futuro));

        assertThrows(PunicaoInvalidaException.class, () ->
                punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.LIMITACAO, RestricaoFuncional.CRIAR_ORGANIZACAO, "Motivo", adminId, null));
    }

    @Test
    @DisplayName("Deve bloquear escrita quando houver BLOQUEIO_PERMANENTE vigente")
    void deveBloquearEscritaComBloqueioPermanente() {
        UUID alvoId = UUID.randomUUID();
        Punicao permanente = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(alvoId)
                .tipo(TipoPunicao.BLOQUEIO_PERMANENTE)
                .motivo("Banimento definitivo")
                .aplicadoPorId(UUID.randomUUID())
                .ativa(true)
                .build();

        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, alvoId))
                .thenReturn(List.of(permanente));

        assertThrows(AlvoPunidoException.class, () ->
                punicaoService.validarPermissaoEscrita(TipoAlvoPunicao.USUARIO, alvoId));
    }

    @Test
    @DisplayName("Deve ignorar advertencia ao validar restricao funcional especifica")
    void deveIgnorarAdvertenciaNaValidacaoDeRestricao() {
        UUID alvoId = UUID.randomUUID();
        Punicao advertencia = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(alvoId)
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Aviso")
                .aplicadoPorId(UUID.randomUUID())
                .ativa(true)
                .build();

        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, alvoId))
                .thenReturn(List.of(advertencia));

        assertDoesNotThrow(() ->
                punicaoService.validarRestricao(TipoAlvoPunicao.USUARIO, alvoId, RestricaoFuncional.CRIAR_ORGANIZACAO));
    }

    @Test
    @DisplayName("Deve listar historico de punicoes do alvo")
    void deveListarHistorico() {
        UUID alvoId = UUID.randomUUID();
        when(punicaoRepository.findByTipoAlvoAndAlvoIdOrderByCriadoEmDesc(TipoAlvoPunicao.USUARIO, alvoId))
                .thenReturn(List.of());

        assertTrue(punicaoService.listarHistorico(TipoAlvoPunicao.USUARIO, alvoId).isEmpty());
        verify(punicaoRepository).findByTipoAlvoAndAlvoIdOrderByCriadoEmDesc(TipoAlvoPunicao.USUARIO, alvoId);
    }

    @Test
    @DisplayName("Deve listar historico do usuario logado escopado a tipoAlvo USUARIO, incluindo revogadas")
    void deveListarPunicoesDoUsuario() {
        UUID usuarioId = UUID.randomUUID();
        Punicao ativa = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(usuarioId)
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .ativa(true)
                .build();
        Punicao revogada = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(usuarioId)
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .ativa(false)
                .build();

        when(punicaoRepository.findByTipoAlvoAndAlvoIdOrderByCriadoEmDesc(TipoAlvoPunicao.USUARIO, usuarioId))
                .thenReturn(List.of(ativa, revogada));

        List<Punicao> resultado = punicaoService.listarPunicoesDoUsuario(usuarioId);

        assertEquals(2, resultado.size());
        assertTrue(resultado.get(0).isAtiva());
        assertEquals(false, resultado.get(1).isAtiva());
        verify(punicaoRepository).findByTipoAlvoAndAlvoIdOrderByCriadoEmDesc(TipoAlvoPunicao.USUARIO, usuarioId);
    }

    // ------------------------------------------------- revogar x perdoar

    @Test
    @DisplayName("Revogacao de ADVERTENCIA deve ser rejeitada como regra de negocio")
    void deveRejeitarRevogacaoDeAdvertencia() {
        UUID punicaoId = UUID.randomUUID();
        Punicao advertencia = Punicao.builder()
                .id(punicaoId)
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .build();
        when(punicaoRepository.findById(punicaoId)).thenReturn(Optional.of(advertencia));

        assertThrows(PunicaoInvalidaException.class,
                () -> punicaoService.revogar(punicaoId, UUID.randomUUID(), "Nao deveria revogar"));
        verify(punicaoRepository, never()).save(any(Punicao.class));
    }

    @Test
    @DisplayName("Perdao deve encerrar o efeito, manter a punicao no historico e notificar o usuario")
    void devePerdoarPunicaoAtivaNotificandoUsuario() {
        UUID punicaoId = UUID.randomUUID();
        UUID usuarioId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Punicao limitacao = Punicao.builder()
                .id(punicaoId)
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(usuarioId)
                .tipo(TipoPunicao.LIMITACAO)
                .restricao(RestricaoFuncional.CRIAR_ORGANIZACAO)
                .motivo("Motivo")
                .aplicadoPorId(adminId)
                .build();
        when(punicaoRepository.findById(punicaoId)).thenReturn(Optional.of(limitacao));
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(
                Usuario.builder().id(usuarioId).email("alvo@exemplo.com").build()));

        Punicao perdoada = punicaoService.perdoar(punicaoId, adminId, "Aplicada por engano");

        assertFalse(perdoada.isAtiva());
        assertTrue(perdoada.estaPerdoada());
        assertEquals(StatusPunicao.PERDOADA, perdoada.statusPunicao());
        verify(notificacaoService).notificar(
                eq(usuarioId),
                eq(TipoNotificacao.PUNICAO_PERDOADA),
                eq("Punição perdoada"),
                anyString(),
                eq(punicaoId));
    }

    @Test
    @DisplayName("Perdao de punicao inexistente, com motivo vazio, de advertencia ou ja inativa deve falhar")
    void deveFalharPerdoarEmCenariosInvalidos() {
        UUID inexistente = UUID.randomUUID();
        when(punicaoRepository.findById(inexistente)).thenReturn(Optional.empty());
        assertThrows(PunicaoInvalidaException.class,
                () -> punicaoService.perdoar(inexistente, UUID.randomUUID(), "Motivo"));

        assertThrows(PunicaoInvalidaException.class,
                () -> punicaoService.perdoar(UUID.randomUUID(), UUID.randomUUID(), "  "));

        Punicao advertencia = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.ADVERTENCIA).motivo("M").aplicadoPorId(UUID.randomUUID())
                .build();
        when(punicaoRepository.findById(advertencia.getId())).thenReturn(Optional.of(advertencia));
        assertThrows(PunicaoInvalidaException.class,
                () -> punicaoService.perdoar(advertencia.getId(), UUID.randomUUID(), "Motivo"));

        Punicao revogada = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO).motivo("M").aplicadoPorId(UUID.randomUUID())
                .ativa(false).revogadaEm(Instant.now()).build();
        when(punicaoRepository.findById(revogada.getId())).thenReturn(Optional.of(revogada));
        assertThrows(PunicaoInvalidaException.class,
                () -> punicaoService.perdoar(revogada.getId(), UUID.randomUUID(), "Motivo"));
    }

    @Test
    @DisplayName("Revogacao notifica o alvo: usuario recebe PUNICAO_REVOGADA com rotulo legivel")
    void revogacaoDeveNotificarUsuario() {
        UUID punicaoId = UUID.randomUUID();
        UUID alvoId = UUID.randomUUID();
        Punicao limitacao = Punicao.builder()
                .id(punicaoId)
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(alvoId)
                .tipo(TipoPunicao.LIMITACAO).motivo("M").aplicadoPorId(UUID.randomUUID())
                .build();
        when(punicaoRepository.findById(punicaoId)).thenReturn(Optional.of(limitacao));
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.findById(alvoId)).thenReturn(Optional.of(
                Usuario.builder().id(alvoId).email("alvo@exemplo.com").build()));

        punicaoService.revogar(punicaoId, UUID.randomUUID(), "Motivo de revogacao");

        verify(notificacaoService).notificar(
                eq(alvoId),
                eq(TipoNotificacao.PUNICAO_REVOGADA),
                eq("Punição revogada"),
                contains("Limitação"),
                eq(punicaoId));
    }

    @Test
    @DisplayName("Revogacao em organizacao notifica dono e gerencia (PUNICAO_REVOGADA)")
    void revogacaoOrganizacaoDeveNotificarDonoGerencia() {
        UUID punicaoId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        Punicao bloqueio = Punicao.builder()
                .id(punicaoId)
                .tipoAlvo(TipoAlvoPunicao.ORGANIZACAO).alvoId(orgId)
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO).motivo("M").aplicadoPorId(UUID.randomUUID())
                .expiraEm(Instant.now().plusSeconds(86400))
                .build();
        when(punicaoRepository.findById(punicaoId)).thenReturn(Optional.of(bloqueio));
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(organizacaoRepository.findById(orgId)).thenReturn(Optional.of(
                Organizacao.builder().id(orgId).nome("Clinica").build()));

        punicaoService.revogar(punicaoId, UUID.randomUUID(), "Motivo de revogacao");

        verify(notificacaoService).notificarOrganizacao(
                eq(orgId),
                eq(TipoNotificacao.PUNICAO_REVOGADA),
                eq("Punição revogada na organização"),
                contains("Bloqueio temporário"),
                eq(punicaoId));
    }

    @Test
    @DisplayName("Bloqueio em organizacao notifica TODOS os membros (nao apenas dono/gerencia)")
    void bloqueioOrganizacaoDeveNotificarTodosMembros() {
        UUID orgId = UUID.randomUUID();
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(organizacaoRepository.findById(orgId)).thenReturn(Optional.of(
                Organizacao.builder().id(orgId).nome("Clinica").build()));

        punicaoService.aplicar(TipoAlvoPunicao.ORGANIZACAO, orgId, TipoPunicao.BLOQUEIO_PERMANENTE,
                null, "Motivo", UUID.randomUUID(), null);

        verify(notificacaoService).notificarTodosMembros(
                eq(orgId),
                eq(TipoNotificacao.PUNICAO_ORGANIZACAO),
                eq("Punição aplicada à organização Clinica"),
                contains("Bloqueio permanente"),
                any(),
                eq(null));
        verify(notificacaoService, never()).notificarOrganizacao(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Mensagem de punicao usa rotulos acentuados e nunca expoe ENUM cru")
    void mensagemPunicaoDeveUsarRotulosAcentuados() {
        UUID alvoId = UUID.randomUUID();
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.findById(alvoId)).thenReturn(Optional.of(
                Usuario.builder().id(alvoId).email("alvo@exemplo.com").build()));

        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.LIMITACAO,
                RestricaoFuncional.CRIAR_ORGANIZACAO, "Motivo", UUID.randomUUID(),
                Instant.now().plusSeconds(86400));

        org.mockito.ArgumentCaptor<String> captor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(notificacaoService).notificar(eq(alvoId), any(), any(), captor.capture(), any());
        String mensagem = captor.getValue();
        assertTrue(mensagem.contains("Tipo: Limitação"));
        assertTrue(mensagem.contains("Restrição: Criar organizações"));
        assertTrue(mensagem.contains("Válida até"));
        assertFalse(mensagem.contains("LIMITACAO"));
        assertFalse(mensagem.contains("CRIAR_ORGANIZACAO"));
    }

    // ------------------------------------------------------------- strikes

    @Test
    @DisplayName("contarStrikes deve consultar o repositorio apenas com os tipos que contam strike")
    void contarStrikesDeveDelegarAoRepositorio() {
        UUID alvoId = UUID.randomUUID();
        when(punicaoRepository.countStrikes(TipoAlvoPunicao.USUARIO, alvoId, PunicaoService.TIPOS_STRIKE))
                .thenReturn(5L);

        long strikes = punicaoService.contarStrikes(TipoAlvoPunicao.USUARIO, alvoId);

        assertEquals(5L, strikes);
        assertEquals(
                List.of(TipoPunicao.LIMITACAO, TipoPunicao.BLOQUEIO_TEMPORARIO, TipoPunicao.BLOQUEIO_PERMANENTE),
                PunicaoService.TIPOS_STRIKE);
    }

    // -------------------------------------------------------------- cascata

    @Test
    @DisplayName("BLOQUEIO_PERMANENTE em usuario deve cascata para todas as organizacoes do dono")
    void deveAplicarCascataParaOrganizacoesDoDono() {
        UUID donoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.findById(donoId)).thenReturn(Optional.of(
                Usuario.builder().id(donoId).email("dono@exemplo.com").build()));

        Organizacao org1 = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica Um")
                .dono(Usuario.builder().id(donoId).build()).build();
        Organizacao org2 = Organizacao.builder()
                .id(UUID.randomUUID()).nome("Clinica Dois")
                .dono(Usuario.builder().id(donoId).build()).build();
        when(organizacaoRepository.findByDonoIdAndStatusNot(donoId,
                StatusOrganizacao.EXCLUIDA))
                .thenReturn(List.of(org1, org2));

        Punicao bloqueio = punicaoService.aplicar(
                TipoAlvoPunicao.USUARIO, donoId, TipoPunicao.BLOQUEIO_PERMANENTE, null,
                "Motivo original", adminId, null);

        assertEquals(TipoPunicao.BLOQUEIO_PERMANENTE, bloqueio.getTipo());

        ArgumentCaptor<Punicao> captor = ArgumentCaptor.forClass(Punicao.class);
        verify(punicaoRepository, times(3)).save(captor.capture());
        List<Punicao> salvas = captor.getAllValues();
        Punicao cascata1 = salvas.get(1);
        Punicao cascata2 = salvas.get(2);

        for (Punicao cascata : List.of(cascata1, cascata2)) {
            assertEquals(TipoAlvoPunicao.ORGANIZACAO, cascata.getTipoAlvo());
            assertEquals(TipoPunicao.BLOQUEIO_PERMANENTE, cascata.getTipo());
            assertTrue(cascata.getMotivo().startsWith("Bloqueio permanente em cascata"));
            assertTrue(cascata.getMotivo().contains("dono@exemplo.com"));
            assertTrue(cascata.getMotivo().contains("Motivo original"));
            assertEquals(adminId, cascata.getAplicadoPorId());
        }
        assertEquals(org1.getId(), cascata1.getAlvoId());
        assertEquals(org2.getId(), cascata2.getAlvoId());

        // Bloqueio permanente (cascata) notifica TODOS os membros de cada organizacao
        verify(notificacaoService).notificarTodosMembros(
                eq(org1.getId()), eq(TipoNotificacao.PUNICAO_ORGANIZACAO),
                anyString(), anyString(), eq(cascata1.getId()), eq(null));
        verify(notificacaoService).notificarTodosMembros(
                eq(org2.getId()), eq(TipoNotificacao.PUNICAO_ORGANIZACAO),
                anyString(), anyString(), eq(cascata2.getId()), eq(null));
    }

    @Test
    @DisplayName("BLOQUEIO_TEMPORARIO e alvo ORGANIZACAO nao devem disparar cascata")
    void naoDeveAplicarCascataForDoBLOQUEIO_PERMANENTEEmUsuario() {
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));

        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, UUID.randomUUID(),
                TipoPunicao.BLOQUEIO_TEMPORARIO, null, "Motivo", UUID.randomUUID(),
                Instant.now().plus(2, ChronoUnit.DAYS));

        punicaoService.aplicar(TipoAlvoPunicao.ORGANIZACAO, UUID.randomUUID(),
                TipoPunicao.BLOQUEIO_PERMANENTE, null, "Motivo", UUID.randomUUID(), null);

        verify(organizacaoRepository, never()).findByDonoIdAndStatusNot(any(), any());
    }

    // --------------------------------------------------------- notificacoes

    @Test
    @DisplayName("Punicao a usuario deve notificar o proprio alvo com o tipo correspondente")
    void deveNotificarUsuarioAlvoDePunicao() {
        UUID alvoId = UUID.randomUUID();
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.findById(alvoId)).thenReturn(Optional.of(
                Usuario.builder().id(alvoId).email("alvo@exemplo.com").build()));

        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA, null,
                "Motivo", UUID.randomUUID(), null);

        verify(notificacaoService).notificar(
                eq(alvoId),
                eq(TipoNotificacao.ADVERTENCIA),
                eq("Advertência registrada"), anyString(), any());

        when(usuarioRepository.findById(alvoId)).thenReturn(Optional.of(
                Usuario.builder().id(alvoId).email("alvo@exemplo.com").build()));
        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.BLOQUEIO_TEMPORARIO, null,
                "Motivo", UUID.randomUUID(), Instant.now().plus(1, ChronoUnit.DAYS));

        verify(notificacaoService).notificar(
                eq(alvoId),
                eq(TipoNotificacao.PUNICAO_BLOQUEIO),
                eq("Bloqueio temporário aplicado à sua conta"), anyString(), any());
    }

    @Test
    @DisplayName("Punicao a organizacao deve notificar dono e gerencia (PUNICAO_ORGANIZACAO)")
    void deveNotificarOrganizacaoQuandoAlvoEOrganizacao() {
        UUID orgId = UUID.randomUUID();
        when(punicaoRepository.save(any(Punicao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(organizacaoRepository.findById(orgId)).thenReturn(Optional.of(
                Organizacao.builder().id(orgId).nome("Clinica").build()));

        punicaoService.aplicar(TipoAlvoPunicao.ORGANIZACAO, orgId, TipoPunicao.LIMITACAO,
                RestricaoFuncional.ENVIAR_CONVITES, "Motivo", UUID.randomUUID(),
                Instant.now().plus(1, ChronoUnit.DAYS));

        verify(notificacaoService).notificarOrganizacao(
                eq(orgId),
                eq(TipoNotificacao.PUNICAO_ORGANIZACAO),
                eq("Punição aplicada à organização Clinica"), anyString(), any());
    }
}