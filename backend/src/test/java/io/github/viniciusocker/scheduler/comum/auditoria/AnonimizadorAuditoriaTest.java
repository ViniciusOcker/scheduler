package io.github.viniciusocker.scheduler.comum.auditoria;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnonimizadorAuditoriaTest {

    @Test
    @DisplayName("mascaraEmail preserva os dois primeiros caracteres do local-part e o dominio")
    void deveMascararEmail() {
        assertEquals("vi***@gmail.com", AnonimizadorAuditoria.mascaraEmail("vinicius@gmail.com"));
        assertEquals("ma***@exemplo.com.br", AnonimizadorAuditoria.mascaraEmail("maria.silva@exemplo.com.br"));
    }

    @Test
    @DisplayName("mascaraEmail lida com local-part curto, sem dominio e valores nulos")
    void deveMascararEmailEmFormatosAtipicos() {
        assertEquals("a***@x.com", AnonimizadorAuditoria.mascaraEmail("a@x.com"));
        assertEquals("ab***", AnonimizadorAuditoria.mascaraEmail("ab"));
        assertEquals("a***", AnonimizadorAuditoria.mascaraEmail(" a "));
        assertNull(AnonimizadorAuditoria.mascaraEmail(null));
        assertNull(AnonimizadorAuditoria.mascaraEmail("  "));
    }

    @Test
    @DisplayName("hmac eh deterministico por segredo e muda com ele (correlacao sem PII)")
    void hmacDeveSerDeterministicoEPorSegredo() {
        String hash1 = AnonimizadorAuditoria.hmac("token-a", "segredo-1");
        String hash2 = AnonimizadorAuditoria.hmac("token-a", "segredo-1");
        String hash3 = AnonimizadorAuditoria.hmac("token-a", "segredo-2");
        String hash4 = AnonimizadorAuditoria.hmac("token-b", "segredo-1");

        assertEquals(hash1, hash2);
        assertEquals(64, hash1.length()); // SHA-256 em hexadecimal
        assertNotEquals(hash1, hash3);
        assertNotEquals(hash1, hash4);
        assertTrue(hash1.matches("[0-9a-f]+"));
    }

    @Test
    @DisplayName("hmacEmail normaliza (trim + minusculas) antes de hashear")
    void hmacEmailDeveNormalizar() {
        assertEquals(
                AnonimizadorAuditoria.hmacEmail("VInicius@Exemplo.COM", "s"),
                AnonimizadorAuditoria.hmacEmail("  vinicius@exemplo.com  ", "s")
        );
    }
}