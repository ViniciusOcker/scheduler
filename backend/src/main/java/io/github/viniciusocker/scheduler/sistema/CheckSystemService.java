package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.StatusOrganizacao;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.EstatisticasPlataforma;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeStatus;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.MigracoesStatus;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * CheckSystem da plataforma (administração de sistema). Após a refatoração de
 * observabilidade, cobre três pilares — <b>migrações/schema</b>,
 * <b>integridade de dados</b> e <b>estatísticas</b> — e publica os resultados
 * como métricas Prometheus (via {@link MetricasSistema}).
 *
 * <p>Métricas de disponibilidade, latência e uptime foram removidas: passou a
 * ser responsabilidade da stack de observabilidade (Prometheus + Loki +
 * Grafana no infra-stab).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckSystemService {

    private final VerificacaoMigracoesService verificacaoMigracoes;
    private final VerificacaoIntegridadeService verificacaoIntegridade;
    private final UsuarioRepository usuarioRepository;
    private final OrganizacaoRepository organizacaoRepository;
    private final MetricasSistema metricas;
    private final AuditoriaLogService auditoriaLog;

    /**
     * Executa a verificação completa (migrações + integridade + estatísticas),
     * atualiza os gauges do Prometheus e registra o evento na auditoria via log.
     */
    @Transactional(readOnly = true)
    public CheckSystemResponse verificar() {
        MigracoesStatus migracoes = verificacaoMigracoes.verificar();
        IntegridadeStatus integridade = verificacaoIntegridade.verificar();

        metricas.atualizar(migracoes, integridade);

        EstatisticasPlataforma estatisticas = new EstatisticasPlataforma(
                usuarioRepository.countByStatus(StatusUsuario.ATIVO),
                usuarioRepository.countByStatus(StatusUsuario.INATIVO),
                usuarioRepository.countByStatus(StatusUsuario.EXCLUIDO),
                organizacaoRepository.countByStatus(StatusOrganizacao.ATIVA),
                organizacaoRepository.countByStatus(StatusOrganizacao.EXCLUIDA)
        );

        String statusGeral = "EM_DIA".equals(migracoes.status()) && "OK".equals(integridade.status())
                ? "OK"
                : "ALERTA";

        auditoriaLog.registrar(new EventoAuditoria(
                EventosAuditoria.INTEGRIDADE_VERIFICADA,
                auditoriaLog.atorAutenticadoAtual(),
                null,
                null,
                "CheckSystem executado: migracoes=" + migracoes.status()
                        + ", integridade=" + integridade.status()
                        + " (" + integridade.totalAnomalias() + " anomalia(s))"
        ));

        return new CheckSystemResponse(statusGeral, Instant.now(), migracoes, integridade, estatisticas);
    }

    /**
     * Mantém os gauges do Prometheus atualizados mesmo sem chamadas
     * administrativas (o Prometheus faz scraping a cada 15s; sem isto, as
     * métricas de domínio só mudariam quando um SYSADMIN abrisse a tela).
     */
    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void atualizarMetricasPeriodicamente() {
        try {
            metricas.atualizar(
                    verificacaoMigracoes.verificar(),
                    verificacaoIntegridade.verificar()
            );
        } catch (RuntimeException e) {
            // Falha transiente de verificação não pode derrubar a aplicação;
            // o próximo tick tenta novamente.
            log.warn("[METRICAS] Falha ao atualizar metricas de sistema: {}", e.getMessage());
        }
    }
}