package io.github.viniciusocker.scheduler.comum.auditoria;

import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

/**
 * Auditoria via log: helper central para registrar eventos críticos em log
 * estruturado JSON (Logback + Loki). Todo evento passa pelo MDC com os campos
 * padronizados — {@code eventType}, {@code actorUuid}, {@code targetUuid},
 * {@code clientIp}, {@code userAgent}, {@code sessionId} e e-mail
 * anonimizado ({@code emailMascarado} + {@code emailHash}) — garantindo que
 * nenhum PII (e-mail cru, JWT cru) seja exposto nos logs.
 *
 * <p>O {@code clientIp} respeita proxy reverso ({@code X-Forwarded-For} →
 * {@code X-Real-IP} → {@code remoteAddr}); o {@code ForwardedHeaderFilter}
 * ({@code server.forward-headers-strategy=framework}) cobre o caso em que o
 * servlet já traduz os cabeçalhos.</p>
 *
 * <p>O logger dedicado {@code AUDITORIA} permite filtrar/capturar os eventos
 * de auditoria independentemente dos logs de aplicação.</p>
 */
@Service
public class AuditoriaLogService {

    public static final String LOGGER_AUDITORIA = "AUDITORIA";

    private static final Logger AUDITORIA = LoggerFactory.getLogger(LOGGER_AUDITORIA);

    private static final String MDC_EVENT_TYPE = "eventType";
    private static final String MDC_ACTOR_UUID = "actorUuid";
    private static final String MDC_TARGET_UUID = "targetUuid";
    private static final String MDC_CLIENT_IP = "clientIp";
    private static final String MDC_USER_AGENT = "userAgent";
    private static final String MDC_SESSION_ID = "sessionId";
    private static final String MDC_EMAIL_MASCARADO = "emailMascarado";
    private static final String MDC_EMAIL_HASH = "emailHash";

    private static final String[] CHAVES_MDC = {
            MDC_EVENT_TYPE, MDC_ACTOR_UUID, MDC_TARGET_UUID, MDC_CLIENT_IP,
            MDC_USER_AGENT, MDC_SESSION_ID, MDC_EMAIL_MASCARADO, MDC_EMAIL_HASH
    };

    /**
     * Segredo HMAC para anonimização (sessão/e-mail). Sem configuração, um
     * segredo aleatório por instância é gerado no startup — a anonimização
     * continua válida; apenas a correlação entre instâncias é perdida.
     */
    private final String segredoHmac;

    public AuditoriaLogService(@Value("${scheduler.auditoria.segredo-hmac:}") String segredoConfigurado) {
        this.segredoHmac = segredoConfigurado == null || segredoConfigurado.isBlank()
                ? UUID.randomUUID().toString()
                : segredoConfigurado;
    }

    /**
     * Registra o evento de auditoria com enriquecimento automático do contexto
     * da requisição (clientIp, userAgent, sessionId anonimizado). Falhas de
     * enriquecimento NUNCA propagam: auditoria não pode quebrar o fluxo de
     * negócio — o evento é logado com os campos disponíveis.
     */
    public void registrar(EventoAuditoria evento) {
        try {
            enriquecerComRequisicao(evento);
            AUDITORIA.info(evento.descricao() != null && !evento.descricao().isBlank()
                    ? evento.descricao()
                    : evento.eventType());
        } catch (RuntimeException e) {
            // Última defesa: loga sem MDC para não perder o evento nem propagar.
            AUDITORIA.warn("Falha ao registrar evento de auditoria {}: {}", evento.eventType(), e.getMessage());
        } finally {
            limparMdc();
        }
    }

    /**
     * UUID do usuário autenticado na requisição corrente (principal do
     * {@code SecurityContextHolder}); null quando não há autenticação
     * (ações de sistema/scheduler ou contextos sem requisição).
     */
    public UUID atorAutenticadoAtual() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof Usuario usuario) {
            return usuario.getId();
        }
        return null;
    }

    private void enriquecerComRequisicao(EventoAuditoria evento) {
        colocar(MDC_EVENT_TYPE, evento.eventType());
        if (evento.actorUuid() != null) {
            colocar(MDC_ACTOR_UUID, evento.actorUuid().toString());
        }
        if (evento.targetUuid() != null) {
            colocar(MDC_TARGET_UUID, evento.targetUuid().toString());
        }

        HttpServletRequest requisicao = requisicaoAtual();
        if (requisicao != null) {
            colocar(MDC_CLIENT_IP, extrairClientIp(requisicao));
            String userAgent = requisicao.getHeader("User-Agent");
            if (userAgent != null && !userAgent.isBlank()) {
                colocar(MDC_USER_AGENT, userAgent);
            }
            colocar(MDC_SESSION_ID, sessionIdAnonimizado(requisicao));
        }

        if (evento.email() != null && !evento.email().isBlank()) {
            colocar(MDC_EMAIL_MASCARADO, AnonimizadorAuditoria.mascaraEmail(evento.email()));
            colocar(MDC_EMAIL_HASH, AnonimizadorAuditoria.hmacEmail(evento.email(), segredoHmac));
        }
    }

    private HttpServletRequest requisicaoAtual() {
        RequestAttributes atributos = RequestContextHolder.getRequestAttributes();
        return atributos instanceof ServletRequestAttributes servletAttributes
                ? servletAttributes.getRequest()
                : null;
    }

    /**
     * clientIp respeitando proxy reverso: primeiro valor de
     * {@code X-Forwarded-For}, depois {@code X-Real-IP} e por fim o
     * {@code remoteAddr} do servlet (que o {@code ForwardedHeaderFilter} já
     * pode ter traduzido).
     */
    static String extrairClientIp(HttpServletRequest requisicao) {
        String forwardedFor = requisicao.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        String realIp = requisicao.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return requisicao.getRemoteAddr();
    }

    /**
     * sessionId anonimizado: HMAC-SHA256 (16 primeiros caracteres hex) do
     * token Bearer — nunca o JWT cru. Sem autenticação, {@code sem-sessao}.
     */
    private String sessionIdAnonimizado(HttpServletRequest requisicao) {
        String authorization = requisicao.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return "sem-sessao";
        }
        String token = authorization.substring("Bearer ".length()).trim();
        if (token.isBlank()) {
            return "sem-sessao";
        }
        return AnonimizadorAuditoria.hmac(token, segredoHmac).substring(0, 16);
    }

    private static void colocar(String chave, String valor) {
        if (valor != null) {
            MDC.put(chave, valor);
        }
    }

    private static void limparMdc() {
        for (String chave : CHAVES_MDC) {
            MDC.remove(chave);
        }
    }
}