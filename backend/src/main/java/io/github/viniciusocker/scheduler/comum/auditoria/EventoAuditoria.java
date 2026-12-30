package io.github.viniciusocker.scheduler.comum.auditoria;

import java.util.UUID;

/**
 * Evento de auditoria via log. Campos obrigatórios/estandarizados que vão para
 * o MDC do log estruturado (JSON/Loki):
 *
 * <ul>
 *   <li>{@code eventType} — ação executada (ver {@link EventosAuditoria});</li>
 *   <li>{@code actorUuid} — UUID de quem executa a ação (pode ser null p/ sistema);</li>
 *   <li>{@code targetUuid} — UUID do alvo da ação (usuário, organização, punição…);</li>
 *   <li>{@code email} — e-mail relacionado (SERÁ ANONIMIZADO antes de logar:
 *       máscara + hash HMAC; nunca PII em texto plano);</li>
 *   <li>{@code descricao} — mensagem legível do evento.</li>
 * </ul>
 *
 * {@code clientIp}, {@code userAgent} e {@code sessionId} (token HMAC-anonimizado)
 * são enriquecidos automaticamente pelo {@link AuditoriaLogService} a partir do
 * contexto da requisição corrente.
 */
public record EventoAuditoria(
        String eventType,
        UUID actorUuid,
        UUID targetUuid,
        String email,
        String descricao
) {

    /** Evento sem alvo/ator (ex.: falha de login com e-mail desconhecido). */
    public static EventoAuditoria semAlvo(String eventType, String email, String descricao) {
        return new EventoAuditoria(eventType, null, null, email, descricao);
    }
}