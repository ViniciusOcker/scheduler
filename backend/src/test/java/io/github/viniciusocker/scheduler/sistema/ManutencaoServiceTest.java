package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoCicloVidaScheduler;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.ManutencaoCicloVidaResponse;
import io.github.viniciusocker.scheduler.usuario.UsuarioCicloVidaScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManutencaoServiceTest {

    @Mock
    private UsuarioCicloVidaScheduler usuarioCicloVidaScheduler;
    @Mock
    private OrganizacaoCicloVidaScheduler organizacaoCicloVidaScheduler;
    @Mock
    private AuditoriaLogService auditoriaLog;

    @InjectMocks
    private ManutencaoService manutencaoService;

    @Test
    @DisplayName("Ciclo de vida de usuarios: retorna resumo (inativados + purgados) e audita com o SYSADMIN")
    void deveExecutarCicloDeVidaDeUsuarios() {
        UUID sysadminId = UUID.randomUUID();
        when(usuarioCicloVidaScheduler.inativarContasSemAtividade()).thenReturn(2);
        when(usuarioCicloVidaScheduler.executarPurgaFisica()).thenReturn(1);

        ManutencaoCicloVidaResponse resposta = manutencaoService.executarCicloVidaUsuarios(sysadminId);

        assertEquals("USUARIOS", resposta.tipo());
        assertEquals(3, resposta.itensProcessados());
        assertEquals(2, resposta.resumo().get("inativados"));
        assertEquals(1, resposta.resumo().get("purgados"));

        ArgumentCaptor<EventoAuditoria> captor = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(auditoriaLog).registrar(captor.capture());
        assertEquals(EventosAuditoria.MANUTENCAO_CICLO_VIDA_USUARIOS, captor.getValue().eventType());
        assertEquals(sysadminId, captor.getValue().actorUuid());
        assertTrue(captor.getValue().descricao().contains("2 inativado(s)"));
    }

    @Test
    @DisplayName("Ciclo de vida de organizacoes: retorna resumo e audita com o SYSADMIN")
    void deveExecutarCicloDeVidaDeOrganizacoes() {
        UUID sysadminId = UUID.randomUUID();
        when(organizacaoCicloVidaScheduler.excluirLogicamenteSemAtividade()).thenReturn(1);
        when(organizacaoCicloVidaScheduler.executarPurgaFisica()).thenReturn(3);

        ManutencaoCicloVidaResponse resposta = manutencaoService.executarCicloVidaOrganizacoes(sysadminId);

        assertEquals("ORGANIZACOES", resposta.tipo());
        assertEquals(4, resposta.itensProcessados());
        assertEquals(1, resposta.resumo().get("excluidasLogicamente"));
        assertEquals(3, resposta.resumo().get("purgadas"));

        ArgumentCaptor<EventoAuditoria> captor = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(auditoriaLog).registrar(captor.capture());
        assertEquals(EventosAuditoria.MANUTENCAO_CICLO_VIDA_ORGANIZACOES, captor.getValue().eventType());
        assertEquals(sysadminId, captor.getValue().actorUuid());
    }
}