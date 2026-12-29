package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.punicao.excecao.AlvoPunidoException;
import io.github.viniciusocker.scheduler.punicao.excecao.PunicaoInvalidaException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

    @InjectMocks
    private PunicaoService punicaoService;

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
}