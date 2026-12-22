package io.github.viniciusocker.scheduler.organizacao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ConviteOrganizacaoTest {

    @Test
    @DisplayName("Deve preencher datas e status PENDENTE no aoCriar quando status for nulo")
    void deveAplicarValoresPadraoNoAoCriar() {
        ConviteOrganizacao convite = ConviteOrganizacao.builder()
                .id(UUID.randomUUID())
                .emailConvidado("conv@exemplo.com")
                .papel(PapelOrganizacao.SECRETARIA)
                .status(null)
                .expiraEm(Instant.now().plus(7, ChronoUnit.DAYS))
                .build();

        convite.aoCriar();

        assertEquals(StatusConvite.PENDENTE, convite.getStatus());
        assertNotNull(convite.getCriadoEm());
        assertNotNull(convite.getAlteradoEm());

        Instant alteradoAnterior = convite.getAlteradoEm();
        convite.aoAtualizar();
        assertFalse(convite.getAlteradoEm().isBefore(alteradoAnterior));
    }

    @Test
    @DisplayName("Deve verificar corretamente se o convite esta expirado")
    void deveVerificarExpiracao() {
        Instant expiraEm = Instant.parse("2026-12-22T12:00:00Z");
        ConviteOrganizacao convite = ConviteOrganizacao.builder()
                .expiraEm(expiraEm)
                .build();

        assertFalse(convite.estaExpirado(expiraEm.minusSeconds(1)));
        assertTrue(convite.estaExpirado(expiraEm));
        assertTrue(convite.estaExpirado(expiraEm.plusSeconds(1)));
    }

    @Test
    @DisplayName("Deve atualizar status nas transicoes aceitar, recusar, cancelar e marcarComoExpirado")
    void deveTransitarStatusCorretamente() {
        ConviteOrganizacao convite = ConviteOrganizacao.builder()
                .expiraEm(Instant.now().plus(1, ChronoUnit.DAYS))
                .build();

        convite.aceitar();
        assertEquals(StatusConvite.ACEITO, convite.getStatus());

        convite.recusar();
        assertEquals(StatusConvite.RECUSADO, convite.getStatus());

        convite.cancelar();
        assertEquals(StatusConvite.CANCELADO, convite.getStatus());

        convite.marcarComoExpirado();
        assertEquals(StatusConvite.EXPIRADO, convite.getStatus());
    }
}