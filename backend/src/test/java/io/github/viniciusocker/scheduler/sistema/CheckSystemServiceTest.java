package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.StatusOrganizacao;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeStatus;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.MigracoesStatus;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckSystemServiceTest {

    @Mock
    private VerificacaoMigracoesService verificacaoMigracoes;
    @Mock
    private VerificacaoIntegridadeService verificacaoIntegridade;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private OrganizacaoRepository organizacaoRepository;
    @Mock
    private MetricasSistema metricas;
    @Mock
    private AuditoriaLogService auditoriaLog;

    @InjectMocks
    private CheckSystemService checkSystemService;

    private static MigracoesStatus migracoesEmDia() {
        return new MigracoesStatus("EM_DIA", 5, null, false, List.of(), null, "Migracoes em dia (5 changesets aplicados)");
    }

    private static IntegridadeStatus integridadeOk() {
        return new IntegridadeStatus("OK", Instant.now(), 0, List.of());
    }

    @Test
    @DisplayName("Verificacao completa: status OK, estatisticas, gauges atualizados e evento de auditoria")
    void deveExecutarVerificacaoCompleta() {
        when(verificacaoMigracoes.verificar()).thenReturn(migracoesEmDia());
        when(verificacaoIntegridade.verificar()).thenReturn(integridadeOk());
        when(usuarioRepository.countByStatus(StatusUsuario.ATIVO)).thenReturn(10L);
        when(usuarioRepository.countByStatus(StatusUsuario.INATIVO)).thenReturn(2L);
        when(usuarioRepository.countByStatus(StatusUsuario.EXCLUIDO)).thenReturn(1L);
        when(organizacaoRepository.countByStatus(StatusOrganizacao.ATIVA)).thenReturn(5L);
        when(organizacaoRepository.countByStatus(StatusOrganizacao.EXCLUIDA)).thenReturn(0L);
        when(auditoriaLog.atorAutenticadoAtual()).thenReturn(null);

        CheckSystemResponse resposta = checkSystemService.verificar();

        assertEquals("OK", resposta.status());
        assertEquals("EM_DIA", resposta.migracoes().status());
        assertEquals("OK", resposta.integridade().status());
        assertEquals(10L, resposta.estatisticas().usuariosAtivos());
        assertEquals(5L, resposta.estatisticas().organizacoesAtivas());
        assertNotNull(resposta.timestamp());

        verify(metricas).atualizar(resposta.migracoes(), resposta.integridade());

        ArgumentCaptor<EventoAuditoria> captor = ArgumentCaptor.forClass(EventoAuditoria.class);
        verify(auditoriaLog).registrar(captor.capture());
        assertEquals(EventosAuditoria.INTEGRIDADE_VERIFICADA, captor.getValue().eventType());
        assertTrue(captor.getValue().descricao().contains("EM_DIA"));
    }

    @Test
    @DisplayName("Anomalias de integridade ou migracoes em alerta produzem status geral ALERTA")
    void deveRetornarAlertaQuandoHouverAnomalias() {
        MigracoesStatus alert = new MigracoesStatus(
                "ALERTA", 5, null, false, List.of("v2|autor|arquivo.yaml"), null, "Migracoes requerem atencao");
        IntegridadeStatus anomalias = new IntegridadeStatus("ALERTA", Instant.now(), 3, List.of());
        when(verificacaoMigracoes.verificar()).thenReturn(alert);
        when(verificacaoIntegridade.verificar()).thenReturn(anomalias);
        when(usuarioRepository.countByStatus(org.mockito.ArgumentMatchers.any()))
                .thenReturn(0L);
        when(organizacaoRepository.countByStatus(org.mockito.ArgumentMatchers.any()))
                .thenReturn(0L);
        when(auditoriaLog.atorAutenticadoAtual()).thenReturn(null);

        CheckSystemResponse resposta = checkSystemService.verificar();

        assertEquals("ALERTA", resposta.status());
        verify(metricas).atualizar(alert, anomalias);
    }

    @Test
    @DisplayName("Falha transiente na atualizacao periodica de metricas nao propagava excecao")
    void atualizacaoPeriodicaDeveEngolirFalhas() {
        when(verificacaoMigracoes.verificar()).thenThrow(new RuntimeException("banco fora"));

        checkSystemService.atualizarMetricasPeriodicamente(); // nao deve lancar
    }
}