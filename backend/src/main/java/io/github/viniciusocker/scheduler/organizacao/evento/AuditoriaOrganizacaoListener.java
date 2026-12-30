package io.github.viniciusocker.scheduler.organizacao.evento;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacao;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacaoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Grava o registro de auditoria no banco (visível ao cliente) e — via
 * {@link AuditoriaLogService} — emite também o log estruturado correspondente:
 * <b>toda ação registrada na tabela de auditoria gera um evento de auditoria
 * via log</b> (requisito de observabilidade). O {@code eventType} é o nome da
 * ação ({@code TipoAcaoAuditoria}), com {@code actorUuid}/{@code targetUuid}
 * e o e-mail do ator anonimizado (o snapshot {@code "Nome (email@dominio)"} é
 * usado apenas para extrair o e-mail, que nunca vai cru ao log).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditoriaOrganizacaoListener {

    private static final Pattern PADRAO_EMAIL_NO_SNAPSHOT = Pattern.compile("\\(([^)]+)\\)\\s*$");

    private final AuditoriaOrganizacaoRepository auditoriaRepository;
    private final AuditoriaLogService auditoriaLog;

    @EventListener
    public void aoOcorrerEvento(OrganizacaoEvento evento) {
        AuditoriaOrganizacao registro = AuditoriaOrganizacao.builder()
                .organizacao(evento.organizacao())
                .atorUsuarioId(evento.atorUsuarioId())
                .atorNomeEmail(evento.atorNomeEmail())
                .acao(evento.acao())
                .detalhes(evento.detalhes())
                .build();

        auditoriaRepository.save(registro);

        log.info("[AUDITORIA-ORG] orgId={} acao={} ator={} detalhes={}",
                evento.organizacao().getId(),
                evento.acao(),
                evento.atorNomeEmail(),
                evento.detalhes());

        String emailAtor = extrairEmailDoSnapshot(evento.atorNomeEmail());
        auditoriaLog.registrar(new EventoAuditoria(
                evento.acao().name(),
                evento.atorUsuarioId(),
                evento.organizacao().getId(),
                emailAtor,
                evento.acao() + " em organizacao " + evento.organizacao().getId()
                        + (evento.detalhes() != null ? ": " + evento.detalhes() : "")
        ));
    }

    /** Extrai o e-mail do snapshot {@code "Nome Sobrenome (email@dominio)"}. */
    static String extrairEmailDoSnapshot(String snapshot) {
        if (snapshot == null) {
            return null;
        }
        Matcher matcher = PADRAO_EMAIL_NO_SNAPSHOT.matcher(snapshot);
        return matcher.find() ? matcher.group(1) : null;
    }
}