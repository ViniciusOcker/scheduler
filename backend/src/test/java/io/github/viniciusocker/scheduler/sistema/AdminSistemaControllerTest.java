package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.EstatisticasPlataforma;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeCorrecaoResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeStatus;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.ManutencaoCicloVidaResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.MigracoesStatus;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * O acesso exclusivo a SYSADMIN em {@code /admin/sistema/**} e garantido pelo
 * {@code SecurityConfig}; os testes cobrem o delegamento para os servicos e a
 * auditoria via log das acoes de manutencao/correcao. O acesso negado
 * (401/403) e validado em teste de integracao de seguranca.
 */
@ExtendWith(MockitoExtension.class)
class AdminSistemaControllerTest {

    @Mock
    private CheckSystemService checkSystemService;
    @Mock
    private VerificacaoIntegridadeService verificacaoIntegridade;
    @Mock
    private ManutencaoService manutencaoService;
    @Mock
    private AuditoriaLogService auditoriaLog;

    @InjectMocks
    private AdminSistemaController controller;

    private static CheckSystemResponse checkEsperado() {
        return new CheckSystemResponse(
                "OK", Instant.now(),
                new MigracoesStatus("EM_DIA", 5, null, false, List.of(), null, "Migracoes em dia"),
                new IntegridadeStatus("OK", Instant.now(), 0, List.of()),
                new EstatisticasPlataforma(1, 0, 0, 1, 0)
        );
    }

    @Test
    @DisplayName("GET /check delega para o CheckSystemService")
    void deveRetornarCheckSystem() {
        CheckSystemResponse esperado = checkEsperado();
        when(checkSystemService.verificar()).thenReturn(esperado);

        ResponseEntity<CheckSystemResponse> response = controller.checkSystem();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(esperado, response.getBody());
        verify(checkSystemService).verificar();
    }

    @Test
    @DisplayName("POST /integridade/corrigir sem corpo faz dry-run por padrao e audita a verificacao")
    void correcaoSemCorpoDeveFazerDryRun() {
        IntegridadeStatus antes = new IntegridadeStatus("ALERTA", Instant.now(), 2, List.of());
        when(verificacaoIntegridade.corrigir(true))
                .thenReturn(new IntegridadeCorrecaoResponse(true, Instant.now(), antes, Map.of(), null));

        ResponseEntity<IntegridadeCorrecaoResponse> response =
                controller.corrigirIntegridade(null, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().dryRun());
        assertNull(response.getBody().depois());
        verify(verificacaoIntegridade).corrigir(true);

        ArgumentCaptor<EventoAuditoria> captor = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(auditoriaLog).registrar(captor.capture());
        assertEquals(EventosAuditoria.INTEGRIDADE_VERIFICADA, captor.getValue().eventType());
        assertTrue(captor.getValue().descricao().contains("dry-run"));
    }

    @Test
    @DisplayName("POST /integridade/corrigir com dryRun=false aplica correcoes e audita")
    void correcaoDeveAplicarEEAuditar() {
        UUID sysadminId = UUID.randomUUID();
        Usuario sysadmin = Usuario.builder().id(sysadminId).build();
        IntegridadeStatus antes = new IntegridadeStatus("ALERTA", Instant.now(), 1, List.of());
        IntegridadeStatus depois = new IntegridadeStatus("OK", Instant.now(), 0, List.of());
        when(verificacaoIntegridade.corrigir(false)).thenReturn(new IntegridadeCorrecaoResponse(
                false, Instant.now(), antes,
                Map.of("USUARIO_SEM_PAPEL_BASE", 1L), depois));

        ResponseEntity<IntegridadeCorrecaoResponse> response = controller.corrigirIntegridade(
                new AdminSistemaController.CorrigirIntegridadeRequest(false), sysadmin);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertFalse(response.getBody().dryRun());
        assertEquals(1L, response.getBody().correcoesAplicadas().get("USUARIO_SEM_PAPEL_BASE"));

        ArgumentCaptor<EventoAuditoria> captor = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(auditoriaLog).registrar(captor.capture());
        assertEquals(EventosAuditoria.INTEGRIDADE_CORRECOES_APLICADAS, captor.getValue().eventType());
        assertEquals(sysadminId, captor.getValue().actorUuid());
    }

    @Test
    @DisplayName("Endpoints de manutencao delegam para o ManutencaoService com o SYSADMIN atual")
    void manutencaoDeveDelegarComAtor() {
        UUID sysadminId = UUID.randomUUID();
        Usuario sysadmin = Usuario.builder().id(sysadminId).build();
        when(manutencaoService.executarCicloVidaUsuarios(sysadminId))
                .thenReturn(new ManutencaoCicloVidaResponse("USUARIOS", Instant.now(), 3,
                        Map.of("inativados", 1, "purgados", 2)));
        when(manutencaoService.executarCicloVidaOrganizacoes(sysadminId))
                .thenReturn(new ManutencaoCicloVidaResponse("ORGANIZACOES", Instant.now(), 0,
                        Map.of("excluidasLogicamente", 0, "purgadas", 0)));

        ResponseEntity<ManutencaoCicloVidaResponse> usuarios =
                controller.manutencaoUsuarios(sysadmin);
        ResponseEntity<ManutencaoCicloVidaResponse> organizacoes =
                controller.manutencaoOrganizacoes(sysadmin);

        assertEquals(3, usuarios.getBody().itensProcessados());
        assertEquals(1, usuarios.getBody().resumo().get("inativados"));
        assertEquals(0, organizacoes.getBody().itensProcessados());
        verify(manutencaoService).executarCicloVidaUsuarios(sysadminId);
        verify(manutencaoService).executarCicloVidaOrganizacoes(sysadminId);
    }
}