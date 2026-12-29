package io.github.viniciusocker.scheduler.organizacao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuditoriaOrganizacaoTest {

    @Test
    @DisplayName("Deve preencher criadoEm no aoCriar e impedir atualizacao lancando UnsupportedOperationException")
    void devePreencherCriadoEmEImpedirAtualizacao() {
        AuditoriaOrganizacao auditoria = AuditoriaOrganizacao.builder()
                .organizacao(Organizacao.builder().id(UUID.randomUUID()).nome("Clinica").build())
                .atorUsuarioId(UUID.randomUUID())
                .atorNomeEmail("Dono (dono@exemplo.com)")
                .acao(TipoAcaoAuditoria.ORGANIZACAO_CRIADA)
                .detalhes("Criada")
                .build();

        assertNull(auditoria.getCriadoEm());
        auditoria.aoCriar();
        assertNotNull(auditoria.getCriadoEm());

        assertThrows(UnsupportedOperationException.class, auditoria::impedirAtualizacao);
    }
}