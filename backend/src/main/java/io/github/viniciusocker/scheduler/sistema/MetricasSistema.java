package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.AnomaliaIntegridade;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeStatus;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.MigracoesStatus;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Métricas de domínio expostas ao Prometheus via Actuator/Micrometer
 * ({@code /actuator/prometheus}). Os gauges são registrados uma única vez
 * (nomes/métricas estáveis) e atualizados a cada verificação do CheckSystem
 * (on-demand pelo endpoint administrativo e periodicamente por
 * {@link CheckSystemService#atualizarMetricasPeriodicamente()}).
 *
 * <p>Métricas (prefixo {@code scheduler_} no Prometheus):</p>
 * <ul>
 *   <li>{@code scheduler_migracoes_aplicados} — changesets aplicados;</li>
 *   <li>{@code scheduler_migracoes_pendentes} — changesets ainda não aplicados;</li>
 *   <li>{@code scheduler_migracoes_falhas} — 1 quando há trava residual
 *       (execução de migração interrompida), 0 caso contrário;</li>
 *   <li>{@code scheduler_migracoes_checksum_incompativel} — 1/0;</li>
 *   <li>{@code scheduler_migracoes_status} — 0 EM_DIA, 1 ALERTA, 2 FALHAS;</li>
 *   <li>{@code scheduler_integridade_contagem} — soma de anomalias;</li>
 *   <li>{@code scheduler_integridade_status} — 0 OK, 1 ALERTA;</li>
 *   <li>{@code scheduler_integridade_anomalias} (tag {@code tipo}) — anomalias
 *       por tipo.</li>
 * </ul>
 *
 * <p><b>Nota de nomenclatura:</b> evita-se o sufixo {@code .total}/{@code _total}
 * nos nomes — a convenção de nomenclatura do Micrometer/Prometheus trata esse
 * sufixo como reservado a contadores e o descarta em gauges (verificado
 * empiricamente: {@code scheduler.integridade.total} era renderizado como
 * {@code scheduler_integridade}).</p>
 */
@Component
public class MetricasSistema {

    private final AtomicLong migracoesTotal = new AtomicLong();
    private final AtomicLong migracoesPendentes = new AtomicLong();
    private final AtomicLong migracoesFalhas = new AtomicLong();
    private final AtomicLong migracoesChecksum = new AtomicLong();
    private final AtomicLong migracoesStatus = new AtomicLong();
    private final AtomicLong integridadeTotal = new AtomicLong();
    private final AtomicLong integridadeStatus = new AtomicLong();
    private final Map<TipoAnomaliaIntegridade, AtomicLong> anomaliasPorTipo =
            new EnumMap<>(TipoAnomaliaIntegridade.class);

    public MetricasSistema(MeterRegistry meterRegistry) {
        gauge(meterRegistry, "scheduler.migracoes.aplicados", migracoesTotal,
                "Total de changesets Liquibase aplicados");
        gauge(meterRegistry, "scheduler.migracoes.pendentes", migracoesPendentes,
                "Changesets do changelog ainda nao aplicados");
        gauge(meterRegistry, "scheduler.migracoes.falhas", migracoesFalhas,
                "1 ha trava residual de migracao (execucao interrompida), 0 caso contrario");
        gauge(meterRegistry, "scheduler.migracoes.checksum_incompativel", migracoesChecksum,
                "1 ha checksum incompativel/drift detectado pelo Liquibase, 0 caso contrario");
        gauge(meterRegistry, "scheduler.migracoes.status", migracoesStatus,
                "Estado das migracoes: 0 EM_DIA, 1 ALERTA, 2 FALHAS");
        gauge(meterRegistry, "scheduler.integridade.contagem", integridadeTotal,
                "Total de anomalias de integridade detectadas");
        gauge(meterRegistry, "scheduler.integridade.status", integridadeStatus,
                "Estado da integridade: 0 OK, 1 ALERTA");

        for (TipoAnomaliaIntegridade tipo : TipoAnomaliaIntegridade.values()) {
            AtomicLong valor = new AtomicLong();
            anomaliasPorTipo.put(tipo, valor);
            Gauge.builder("scheduler.integridade.anomalias", valor, AtomicLong::doubleValue)
                    .description("Anomalias de integridade por tipo")
                    .tag("tipo", tipo.name())
                    .register(meterRegistry);
        }
    }

    /** Atualiza todos os gauges a partir do resultado de uma verificação. */
    public void atualizar(MigracoesStatus migracoes, IntegridadeStatus integridade) {
        migracoesTotal.set(migracoes.totalChangesets());
        migracoesPendentes.set(migracoes.pendentes().size());
        migracoesFalhas.set(migracoes.bloqueado() ? 1 : 0);
        migracoesChecksum.set(migracoes.checksumMensagem() != null ? 1 : 0);
        migracoesStatus.set(codigoStatusMigracoes(migracoes.status()));

        integridadeTotal.set(integridade.totalAnomalias());
        integridadeStatus.set("OK".equals(integridade.status()) ? 0 : 1);

        for (TipoAnomaliaIntegridade tipo : TipoAnomaliaIntegridade.values()) {
            anomaliasPorTipo.get(tipo).set(quantidadeDe(integridade, tipo));
        }
    }

    private static long codigoStatusMigracoes(String status) {
        return switch (status) {
            case "EM_DIA" -> 0;
            case "ALERTA" -> 1;
            case "FALHAS" -> 2;
            default -> 1;
        };
    }

    private static long quantidadeDe(IntegridadeStatus integridade, TipoAnomaliaIntegridade tipo) {
        return integridade.anomalias().stream()
                .filter(anomalia -> tipo.name().equals(anomalia.tipo()))
                .mapToLong(AnomaliaIntegridade::quantidade)
                .findFirst()
                .orElse(0L);
    }

    private static void gauge(
            MeterRegistry meterRegistry,
            String nome,
            AtomicLong valor,
            String descricao) {
        Gauge.builder(nome, valor, AtomicLong::doubleValue)
                .description(descricao)
                .register(meterRegistry);
    }
}