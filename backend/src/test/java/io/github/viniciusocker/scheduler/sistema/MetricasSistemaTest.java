package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.AnomaliaIntegridade;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeStatus;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.MigracoesStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MetricasSistemaTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MetricasSistema metricas = new MetricasSistema(registry);

    private static MigracoesStatus migracoes(
            String status, long total, List<String> pendentes, boolean bloqueado, String checksum) {
        return new MigracoesStatus(status, total, null, bloqueado, pendentes, checksum, "msg");
    }

    private static IntegridadeStatus integridade(long total, AnomaliaIntegridade... anomalias) {
        return new IntegridadeStatus(total == 0 ? "OK" : "ALERTA", Instant.now(), total, List.of(anomalias));
    }

    @Test
    @DisplayName("Gauges de migracao refletem total, pendentes, falhas, checksum e status")
    void devePublicarGaugesDeMigracoes() {
        metricas.atualizar(
                migracoes("ALERTA", 12, List.of("v2|autor|arq.yaml", "v3|autor|arq.yaml"), false, "checksum drift"),
                integridade(0)
        );

        assertEquals(12, registry.find("scheduler.migracoes.aplicados").gauge().value(), 0.001);
        assertEquals(2, registry.find("scheduler.migracoes.pendentes").gauge().value(), 0.001);
        assertEquals(0, registry.find("scheduler.migracoes.falhas").gauge().value(), 0.001);
        assertEquals(1, registry.find("scheduler.migracoes.checksum_incompativel").gauge().value(), 0.001);
        assertEquals(1, registry.find("scheduler.migracoes.status").gauge().value(), 0.001); // ALERTA
    }

    @Test
    @DisplayName("Trava residual vira gauge de falhas=1 e status=FALHAS (2)")
    void travasResiduaisDevemMarcarFalhas() {
        metricas.atualizar(migracoes("FALHAS", 10, List.of(), true, null), integridade(0));

        assertEquals(1, registry.find("scheduler.migracoes.falhas").gauge().value(), 0.001);
        assertEquals(2, registry.find("scheduler.migracoes.status").gauge().value(), 0.001);
    }

    @Test
    @DisplayName("Gauge de integridade publica total, status e anomalias por tipo (tag)")
    void devePublicarGaugesDeIntegridadePorTipo() {
        metricas.atualizar(
                migracoes("EM_DIA", 10, List.of(), false, null),
                integridade(5,
                        new AnomaliaIntegridade("USUARIO_SEM_PAPEL_BASE", "desc", 3, List.of("u1")),
                        new AnomaliaIntegridade("MEMBRO_ORFAO", "desc", 2, List.of("m1", "m2")))
        );

        assertEquals(5, registry.find("scheduler.integridade.contagem").gauge().value(), 0.001);
        assertEquals(1, registry.find("scheduler.integridade.status").gauge().value(), 0.001); // ALERTA
        assertEquals(3, registry.find("scheduler.integridade.anomalias")
                .tag("tipo", "USUARIO_SEM_PAPEL_BASE").gauge().value(), 0.001);
        assertEquals(2, registry.find("scheduler.integridade.anomalias")
                .tag("tipo", "MEMBRO_ORFAO").gauge().value(), 0.001);
        // Tipos sem anomalia ficam com gauge 0 (registrado uma unica vez no construtor)
        assertEquals(0, registry.find("scheduler.integridade.anomalias")
                .tag("tipo", "EMAIL_DUPLICADO").gauge().value(), 0.001);
    }

    @Test
    @DisplayName("Integridade OK publica status 0 e zera contadores apos atualizacoes posteriores")
    void integridadeOkZeraGauges() {
        metricas.atualizar(migracoes("EM_DIA", 10, List.of(), false, null), integridade(4,
                new AnomaliaIntegridade("EMAIL_DUPLICADO", "desc", 4, List.of("a@b.com"))));
        assertEquals(1, registry.find("scheduler.integridade.status").gauge().value(), 0.001);

        metricas.atualizar(migracoes("EM_DIA", 10, List.of(), false, null), integridade(0));

        assertEquals(0, registry.find("scheduler.integridade.status").gauge().value(), 0.001);
        assertEquals(0, registry.find("scheduler.integridade.contagem").gauge().value(), 0.001);
        assertEquals(0, registry.find("scheduler.integridade.anomalias")
                .tag("tipo", "EMAIL_DUPLICADO").gauge().value(), 0.001);
    }
}