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
}