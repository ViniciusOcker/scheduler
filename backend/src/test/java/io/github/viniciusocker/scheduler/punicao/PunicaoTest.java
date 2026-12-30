package io.github.viniciusocker.scheduler.punicao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PunicaoTest {

    @Test
    @DisplayName("Deve preencher criadoEm no aoCriar")
    void devePreencherCriadoEmNoAoCriar() {
        Punicao punicao = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .build();

        assertNull(punicao.getCriadoEm());
        punicao.aoCriar();
        assertNotNull(punicao.getCriadoEm());
    }

    @Test
    @DisplayName("Deve retornar false em estaVigente quando punicao estiver inativa")
    void deveRetornarFalseQuandoInativa() {
        Punicao inativa = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .ativa(false)
                .build();

        assertFalse(inativa.estaVigente(Instant.now()));
    }

    @Test
    @DisplayName("Deve impedir revogar punicao que ja esta inativa")
    void deveImpedirRevogarPunicaoInativa() {
        Punicao inativa = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .ativa(false)
                .build();

        assertThrows(IllegalStateException.class, () -> inativa.revogar(UUID.randomUUID(), "Motivo"));
    }

    @Test
    @DisplayName("Advertencia nao deve poder ser revogada")
    void advertenciaNaoDeveSerRevogavel() {
        Punicao advertencia = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .build();

        assertThrows(IllegalStateException.class, () -> advertencia.revogar(UUID.randomUUID(), "Motivo"));
        assertTrue(advertencia.isAtiva());
    }

    @Test
    @DisplayName("Perdao deve encerrar o efeito ativo mantendo a punicao registrada")
    void perdoarDeveEncerrarEfeitoMantendoRegistro() {
        Punicao bloqueio = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .build();

        UUID adminId = UUID.randomUUID();
        bloqueio.perdoar(adminId, "Aplicada por engano");

        assertFalse(bloqueio.isAtiva());
        assertTrue(bloqueio.estaPerdoada());
        assertFalse(bloqueio.estaRevogada());
        assertNotNull(bloqueio.getPerdoadaEm());
        assertEquals(adminId, bloqueio.getPerdoadaPorId());
        assertEquals("Aplicada por engano", bloqueio.getMotivoPerdao());
        assertFalse(bloqueio.estaVigente(Instant.now()));
    }

    @Test
    @DisplayName("Advertencia e punicao inativa nao devem poder ser perdoadas")
    void perdoarDeveRejeitarAdvertenciaEPunicaoInativa() {
        Punicao advertencia = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .build();
        assertThrows(IllegalStateException.class, () -> advertencia.perdoar(UUID.randomUUID(), "Motivo"));

        Punicao revogada = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.LIMITACAO)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .ativa(false)
                .revogadaEm(Instant.now())
                .build();
        assertThrows(IllegalStateException.class, () -> revogada.perdoar(UUID.randomUUID(), "Motivo"));
    }

    @Test
    @DisplayName("statusPunicao deve refletir ATIVA, PERDOADA e REVOGADA")
    void statusPunicaoDeveRefletirSituacao() {
        Punicao ativa = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.LIMITACAO).motivo("M").aplicadoPorId(UUID.randomUUID())
                .build();
        assertEquals(StatusPunicao.ATIVA, ativa.statusPunicao());

        Punicao perdoada = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.BLOQUEIO_PERMANENTE).motivo("M").aplicadoPorId(UUID.randomUUID())
                .ativa(false).perdoadaEm(Instant.now()).build();
        assertEquals(StatusPunicao.PERDOADA, perdoada.statusPunicao());

        Punicao revogada = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO).motivo("M").aplicadoPorId(UUID.randomUUID())
                .ativa(false).revogadaEm(Instant.now()).build();
        assertEquals(StatusPunicao.REVOGADA, revogada.statusPunicao());
    }

    @Test
    @DisplayName("contaComoStrike: LIMITACAO/BLOQUEIO_* contam; ADVERTENCIA e revogada nao; perdoada sim")
    void contaComoStrikeDeveSeguirRegraDosTiposENaoRevogacao() {
        UUID alvo = UUID.randomUUID();
        UUID admin = UUID.randomUUID();

        Punicao advertencia = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(alvo)
                .tipo(TipoPunicao.ADVERTENCIA).motivo("M").aplicadoPorId(admin).build();
        assertFalse(advertencia.contaComoStrike());

        Punicao limitacao = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(alvo)
                .tipo(TipoPunicao.LIMITACAO).motivo("M").aplicadoPorId(admin).build();
        assertTrue(limitacao.contaComoStrike());

        Punicao bloqueioTemporario = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(alvo)
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO).motivo("M").aplicadoPorId(admin).build();
        assertTrue(bloqueioTemporario.contaComoStrike());

        Punicao bloqueioPermanente = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(alvo)
                .tipo(TipoPunicao.BLOQUEIO_PERMANENTE).motivo("M").aplicadoPorId(admin).build();
        assertTrue(bloqueioPermanente.contaComoStrike());

        Punicao revogada = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(alvo)
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO).motivo("M").aplicadoPorId(admin)
                .ativa(false).revogadaEm(Instant.now()).build();
        assertFalse(revogada.contaComoStrike());

        Punicao perdoada = Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(alvo)
                .tipo(TipoPunicao.LIMITACAO).motivo("M").aplicadoPorId(admin)
                .ativa(false).perdoadaEm(Instant.now()).build();
        assertTrue(perdoada.contaComoStrike(), "Punicao perdoada continua contando como strike");
    }

    @Test
    @DisplayName("rotulo() devolve rotulos pt-BR legiveis e nunca o ENUM cru")
    void rotulosDevemSerLegiveis() {
        assertEquals("Advertência", TipoPunicao.ADVERTENCIA.rotulo());
        assertEquals("Limitação", TipoPunicao.LIMITACAO.rotulo());
        assertEquals("Bloqueio temporário", TipoPunicao.BLOQUEIO_TEMPORARIO.rotulo());
        assertEquals("Bloqueio permanente", TipoPunicao.BLOQUEIO_PERMANENTE.rotulo());

        assertEquals("Criar organizações", RestricaoFuncional.CRIAR_ORGANIZACAO.rotulo());
        assertEquals("Aceitar convites", RestricaoFuncional.ACEITAR_CONVITES.rotulo());
        assertEquals("Enviar convites", RestricaoFuncional.ENVIAR_CONVITES.rotulo());
        assertEquals("Editar dados da organização", RestricaoFuncional.EDITAR_DADOS_ORGANIZACAO.rotulo());
        assertEquals("Criar novos agendamentos", RestricaoFuncional.CRIAR_NOVOS_AGENDAMENTOS.rotulo());

        for (TipoPunicao tipo : TipoPunicao.values()) {
            assertNotEquals(tipo.name(), tipo.rotulo(), "Rotulo nao pode expor o ENUM cru");
        }
        for (RestricaoFuncional restricao : RestricaoFuncional.values()) {
            assertNotEquals(restricao.name(), restricao.rotulo(), "Rotulo nao pode expor o ENUM cru");
        }
    }
}