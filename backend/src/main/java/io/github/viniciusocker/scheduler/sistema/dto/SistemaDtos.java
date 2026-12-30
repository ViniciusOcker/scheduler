package io.github.viniciusocker.scheduler.sistema.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * DTOs do CheckSystem (administração de sistema). Após a refatoração de
 * observabilidade, o CheckSystem cobre três pilares: migrações/schema,
 * integridade de dados e estatísticas da plataforma. Métricas de
 * disponibilidade/latência/uptime foram removidas (responsabilidade da stack
 * de observabilidade: Prometheus + Loki + Grafana).
 */
public final class SistemaDtos {

    private SistemaDtos() {
    }

    public record CheckSystemResponse(
            String status,
            Instant timestamp,
            MigracoesStatus migracoes,
            IntegridadeStatus integridade,
            EstatisticasPlataforma estatisticas
    ) {
    }

    /**
     * Pilar 1 — Migrações e schema (Liquibase).
     *
     * @param status             {@code EM_DIA} (nada pendente, sem falhas),
     *                           {@code ALERTA} (changesets pendentes ou checksum
     *                           incompatível) ou {@code FALHAS} (lock residual de
     *                           execução interrompida)
     * @param totalChangesets    total de changesets aplicados ({@code DATABASECHANGELOG})
     * @param ultimoChangeset    último changeset aplicado (nullable)
     * @param bloqueado          {@code DATABASECHANGELOGLOCK.LOCKED = true} (execução
     *                           interrompida/pendendo liberação)
     * @param pendentes          changesets existentes no changelog mas ainda não aplicados
     *                           ({@code id|autor|arquivo}); vazio se a verificação via
     *                           API do Liquibase estiver indisponível
     * @param checksumMensagem    {@code null} quando a validação passa; caso contrário,
     *                           o resumo do erro (checksum incompatível/drift)
     * @param mensagem           resumo legível do estado
     */
    public record MigracoesStatus(
            String status,
            long totalChangesets,
            UltimoChangeset ultimoChangeset,
            boolean bloqueado,
            List<String> pendentes,
            String checksumMensagem,
            String mensagem
    ) {
    }

    public record UltimoChangeset(
            String id,
            String autor,
            String arquivo,
            Instant dataExecucao,
            String md5
    ) {
    }

    /**
     * Pilar 2 — Integridade de dados.
     *
     * @param status         {@code OK} (nenhuma anomalia) ou {@code ALERTA}
     * @param verificadaEm   instante da verificação
     * @param totalAnomalias soma de todas as anomalias detectadas
     * @param anomalias      anomalias por tipo (quantidade + identificadores)
     */
    public record IntegridadeStatus(
            String status,
            Instant verificadaEm,
            long totalAnomalias,
            List<AnomaliaIntegridade> anomalias
    ) {
    }

    public record AnomaliaIntegridade(
            String tipo,
            String descricao,
            long quantidade,
            List<String> alvos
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

    /**
     * Resultado da verificação de integridade com opção de correção.
     *
     * @param dryRun              {@code true} apenas diagnostica (nenhuma correção é
     *                            aplicada); {@code false} aplica as correções seguras
     * @param antes               estado da integridade antes das correções
     * @param correcoesAplicadas tipo de anomalia → quantidade corrigida (vazio no dry-run)
     * @param depois              estado após as correções ({@code null} no dry-run)
     */
    public record IntegridadeCorrecaoResponse(
            boolean dryRun,
            Instant executadaEm,
            IntegridadeStatus antes,
            Map<String, Long> correcoesAplicadas,
            IntegridadeStatus depois
    ) {
    }

    /**
     * Resumo da execução manual de um job de ciclo de vida (SYSADMIN).
     *
     * @param tipo            {@code USUARIOS} ou {@code ORGANIZACOES}
     * @param itensProcessados total de itens processados pelos jobs do scheduler
     * @param resumo         detalhamento por job (ex.: {@code inativados}, {@code purgados})
     */
    public record ManutencaoCicloVidaResponse(
            String tipo,
            Instant executadaEm,
            int itensProcessados,
            Map<String, Integer> resumo
    ) {
    }
}