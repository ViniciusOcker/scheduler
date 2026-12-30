package io.github.viniciusocker.scheduler.comum.auditoria;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class AuditoriaLogServiceTest {

    private static final String SEGREDO = "segredo-de-teste";

    private AuditoriaLogService service;
    private ListAppender<ILoggingEvent> appender;
    private Logger loggerAuditoria;

    @BeforeEach
    void setUp() {
        service = new AuditoriaLogService(SEGREDO);
        loggerAuditoria = (Logger) org.slf4j.LoggerFactory.getLogger(AuditoriaLogService.LOGGER_AUDITORIA);
        appender = new ListAppender<>();
        appender.start();
        loggerAuditoria.addAppender(appender);
        MDC.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    @AfterEach
    void tearDown() {
        loggerAuditoria.detachAppender(appender);
        MDC.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    private void comRequisicao(MockHttpServletRequest requisicao) {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requisicao));
    }

    @Test
    @DisplayName("Evento com requisicao: MDC padronizado e nenhum PII cru no log")
    void deveRegistrarEventoComCamposPadronizadosESemPii() {
        UUID atorId = UUID.randomUUID();
        UUID alvoId = UUID.randomUUID();
        String tokenJwt = "eyJhbGciOiJIUzI1NiJ9.token.secreto";

        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.addHeader("X-Forwarded-For", "203.0.113.7, 10.0.0.1");
        requisicao.addHeader("User-Agent", "Mozilla/5.0 (testes)");
        requisicao.addHeader("Authorization", "Bearer " + tokenJwt);
        comRequisicao(requisicao);

        service.registrar(new EventoAuditoria(
                EventosAuditoria.LOGIN_SUCESSO, atorId, alvoId, "vinicius@gmail.com", "Login realizado"
        ));

        assertEquals(1, appender.list.size());
        ILoggingEvent evento = appender.list.get(0);
        assertEquals("Login realizado", evento.getFormattedMessage());

        var mdc = evento.getMDCPropertyMap();
        assertEquals(EventosAuditoria.LOGIN_SUCESSO, mdc.get("eventType"));
        assertEquals(atorId.toString(), mdc.get("actorUuid"));
        assertEquals(alvoId.toString(), mdc.get("targetUuid"));
        // clientIp respeita X-Forwarded-For (primeiro valor)
        assertEquals("203.0.113.7", mdc.get("clientIp"));
        assertEquals("Mozilla/5.0 (testes)", mdc.get("userAgent"));
        // sessionId anonimizado (HMAC), nunca o token cru
        assertNotNull(mdc.get("sessionId"));
        assertEquals(16, mdc.get("sessionId").length());
        assertFalse(mdc.get("sessionId").contains(tokenJwt));
        // e-mail mascarado + hash, nunca cru
        assertEquals("vi***@gmail.com", mdc.get("emailMascarado"));
        assertNotNull(mdc.get("emailHash"));

        String saidaCompleta = evento.getFormattedMessage() + mdc.toString();
        assertFalse(saidaCompleta.contains("vinicius@gmail.com"));
        assertFalse(saidaCompleta.contains(tokenJwt));
    }

    @Test
    @DisplayName("clientIp usa X-Real-IP e depois remoteAddr quando nao ha X-Forwarded-For")
    void deveResolverClientIpRespeitandoProxy() {
        MockHttpServletRequest comRealIp = new MockHttpServletRequest();
        comRealIp.addHeader("X-Real-IP", "198.51.100.3");
        comRealIp.setRemoteAddr("127.0.0.1");
        comRequisicao(comRealIp);
        service.registrar(new EventoAuditoria("E1", null, null, null, "um"));
        assertEquals("198.51.100.3", appender.list.get(0).getMDCPropertyMap().get("clientIp"));

        appender.list.clear();
        MockHttpServletRequest semHeaders = new MockHttpServletRequest();
        semHeaders.setRemoteAddr("192.0.2.44");
        comRequisicao(semHeaders);
        service.registrar(new EventoAuditoria("E2", null, null, null, "dois"));
        assertEquals("192.0.2.44", appender.list.get(0).getMDCPropertyMap().get("clientIp"));
    }

    @Test
    @DisplayName("Sem requisicao (scheduler/CLI): evento registrado sem campos de request")
    void deveRegistrarSemRequisicao() {
        service.registrar(new EventoAuditoria(
                EventosAuditoria.CICLO_VIDA_USUARIO_PURGADO, null, UUID.randomUUID(), null, "Purga"
        ));

        assertEquals(1, appender.list.size());
        var mdc = appender.list.get(0).getMDCPropertyMap();
        assertEquals(EventosAuditoria.CICLO_VIDA_USUARIO_PURGADO, mdc.get("eventType"));
        assertNull(mdc.get("clientIp"));
        assertNull(mdc.get("sessionId"));
    }

    @Test
    @DisplayName("MDC e limpo apos o registro (nao vaza entre eventos)")
    void deveLimparMdcAposRegistrar() {
        service.registrar(new EventoAuditoria("E1", UUID.randomUUID(), null, "a@b.com", "um"));

        for (String chave : new String[]{"eventType", "actorUuid", "targetUuid", "clientIp",
                "userAgent", "sessionId", "emailMascarado", "emailHash"}) {
            assertNull(MDC.get(chave), "MDC nao limpo: " + chave);
        }
    }

    @Test
    @DisplayName("sessionId sem token Bearer e 'sem-sessao'")
    void sessionIdSemAutenticacao() {
        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.addHeader("Authorization", "Basic abc123");
        comRequisicao(requisicao);

        service.registrar(new EventoAuditoria("E1", null, null, null, "um"));

        assertEquals("sem-sessao", appender.list.get(0).getMDCPropertyMap().get("sessionId"));
    }

    @Test
    @DisplayName("Sem segredo configurado, gera segredo aleatorio por instancia (anonimizacao segue valida)")
    void segredoAleatorioQuandoNaoConfigurado() {
        AuditoriaLogService semSegredo = new AuditoriaLogService("");
        AuditoriaLogService outraInstancia = new AuditoriaLogService("");

        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.addHeader("Authorization", "Bearer token-x");
        comRequisicao(requisicao);

        semSegredo.registrar(new EventoAuditoria("E1", null, null, null, "um"));
        String sessionId1 = appender.list.get(0).getMDCPropertyMap().get("sessionId");

        appender.list.clear();
        semSegredo.registrar(new EventoAuditoria("E2", null, null, null, "dois"));
        String sessionId2 = appender.list.get(0).getMDCPropertyMap().get("sessionId");

        // Deterministico dentro da instancia (mesmo token -> mesmo sessionId)
        assertEquals(sessionId1, sessionId2);

        // Instancias diferentes geram segredos diferentes: o mesmo token produz
        // sessionIds distintos entre elas (correlacao por instancia, sem PII).
        appender.list.clear();
        outraInstancia.registrar(new EventoAuditoria("E3", null, null, null, "tres"));
        String sessionIdOutraInstancia = appender.list.get(0).getMDCPropertyMap().get("sessionId");
        assertNotEquals(sessionId1, sessionIdOutraInstancia);
    }
}