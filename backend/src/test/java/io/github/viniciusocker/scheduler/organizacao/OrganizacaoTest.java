package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.usuario.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrganizacaoTest {

    @Test
    @DisplayName("Deve aplicar datas e status ATIVA no aoCriar quando status for nulo")
    void deveAplicarValoresPadraoNoAoCriar() {
        Organizacao org = Organizacao.builder()
                .nome("Clinica Vida")
                .status(null)
                .build();

        org.aoCriar();

        assertEquals(StatusOrganizacao.ATIVA, org.getStatus());
        assertTrue(org.estaAtiva());
        assertFalse(org.estaExcluida());
        assertNotNull(org.getCriadoEm());
        assertNotNull(org.getAlteradoEm());
        assertNotNull(org.getUltimaAtividadeEm());

        Instant alteradoAnterior = org.getAlteradoEm();
        org.aoAtualizar();
        assertFalse(org.getAlteradoEm().isBefore(alteradoAnterior));
    }

    @Test
    @DisplayName("Deve validar todos os cenarios de ehDono (usuarioId nulo, dono nulo, diferente e igual)")
    void deveValidarEhDono() {
        UUID donoId = UUID.randomUUID();
        Usuario dono = Usuario.builder().id(donoId).build();

        Organizacao orgSemDono = Organizacao.builder().nome("Sem Dono").dono(null).build();
        assertFalse(orgSemDono.ehDono(null));
        assertFalse(orgSemDono.ehDono(donoId));

        Organizacao orgComDono = Organizacao.builder().nome("Com Dono").dono(dono).build();
        assertFalse(orgComDono.ehDono(null));
        assertFalse(orgComDono.ehDono(UUID.randomUUID()));
        assertTrue(orgComDono.ehDono(donoId));
    }

    @Test
    @DisplayName("Deve alterar nome com trim e transferir posse atualizando ultimaAtividadeEm")
    void deveAlterarNomeETransferirPosse() {
        Usuario dono = Usuario.builder().id(UUID.randomUUID()).build();
        Usuario novoDono = Usuario.builder().id(UUID.randomUUID()).build();
        Organizacao org = Organizacao.builder()
                .nome("Antigo")
                .dono(dono)
                .build();

        org.alterarNome("  Novo Nome  ");
        assertEquals("Novo Nome", org.getNome());
        assertNotNull(org.getUltimaAtividadeEm());

        org.transferirPosse(novoDono);
        assertEquals(novoDono, org.getDono());
    }

    @Test
    @DisplayName("Deve excluir logicamente com janela de 30 dias, impedir dupla exclusao e restaurar corretamente")
    void deveExcluirERestaurarOrganizacao() {
        Organizacao org = Organizacao.builder()
                .nome("Clinica")
                .status(StatusOrganizacao.ATIVA)
                .build();

        // Nao pode restaurar uma organizacao ATIVA
        assertThrows(IllegalStateException.class, org::restaurar);

        Instant referencia = Instant.parse("2026-12-22T10:00:00Z");
        org.excluirLogicamente(referencia);

        assertEquals(StatusOrganizacao.EXCLUIDA, org.getStatus());
        assertFalse(org.estaAtiva());
        assertTrue(org.estaExcluida());
        assertEquals(referencia, org.getExcluidaEm());
        assertEquals(referencia.plus(30, ChronoUnit.DAYS), org.getExclusaoFisicaPrevistaPara());

        // Nao pode excluir novamente
        assertThrows(IllegalStateException.class, () -> org.excluirLogicamente(Instant.now()));

        // Restaura corretamente
        org.restaurar();
        assertEquals(StatusOrganizacao.ATIVA, org.getStatus());
        assertTrue(org.estaAtiva());
        assertFalse(org.estaExcluida());
        assertNull(org.getExcluidaEm());
        assertNull(org.getExclusaoFisicaPrevistaPara());
        assertNotNull(org.getUltimaAtividadeEm());
    }

    @Test
    @DisplayName("rotulo() de PapelOrganizacao devolve rotulos pt-BR legiveis")
    void rotuloPapelOrganizacaoDeveSerLegivel() {
        assertEquals("Gerência", PapelOrganizacao.GERENCIA.rotulo());
        assertEquals("Secretaria", PapelOrganizacao.SECRETARIA.rotulo());
        assertEquals("Atendente", PapelOrganizacao.ATENDENTE.rotulo());

        for (PapelOrganizacao papel : PapelOrganizacao.values()) {
            assertNotEquals(papel.name(), papel.rotulo(), "Rotulo nao pode expor o ENUM cru");
        }
    }
}