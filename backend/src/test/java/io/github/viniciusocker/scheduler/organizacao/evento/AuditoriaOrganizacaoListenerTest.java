package io.github.viniciusocker.scheduler.organizacao.evento;

import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacao;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.TipoAcaoAuditoria;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditoriaOrganizacaoListenerTest {

    @Mock
    private AuditoriaOrganizacaoRepository auditoriaRepository;

    @InjectMocks
    private AuditoriaOrganizacaoListener listener;

    @Test
    @DisplayName("Deve persistir registro de auditoria ao receber OrganizacaoEvento")
    void devePersistirAuditoria() {
        UUID orgId = UUID.randomUUID();
        UUID atorId = UUID.randomUUID();
        Organizacao org = Organizacao.builder().id(orgId).nome("Clinica").build();
        OrganizacaoEvento evento = new OrganizacaoEvento(
                org, atorId, "Dono (dono@exemplo.com)",
                TipoAcaoAuditoria.ORGANIZACAO_CRIADA, "Organizacao criada"
        );

        listener.aoOcorrerEvento(evento);

        ArgumentCaptor<AuditoriaOrganizacao> captor = ArgumentCaptor.forClass(AuditoriaOrganizacao.class);
        verify(auditoriaRepository).save(captor.capture());

        AuditoriaOrganizacao salvo = captor.getValue();
        assertEquals(org, salvo.getOrganizacao());
        assertEquals(atorId, salvo.getAtorUsuarioId());
        assertEquals(TipoAcaoAuditoria.ORGANIZACAO_CRIADA, salvo.getAcao());
        assertEquals("Organizacao criada", salvo.getDetalhes());
    }
}