package io.github.viniciusocker.scheduler.sistema.dto;

import java.time.Instant;

public final class SistemaDtos {

    private SistemaDtos() {
    }

    public record CheckSystemResponse(
            String status,
            Instant timestamp,
            long uptimeSegundos,
            StatusBancoDados bancoDados,
            EstatisticasPlataforma estatisticas
    ) {
    }

    public record StatusBancoDados(
            String status,
            long latenciaMs
    ) {
    }

    public record EstatisticasPlataforma(
            long usuariosAtivos,
            long usuariosInativos,
            long usuariosExcluidos,
            long organizacoesAtivas,
            long organizacoesExcluidas
    ) {
    }
}