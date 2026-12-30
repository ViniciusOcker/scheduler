package io.github.viniciusocker.scheduler.comum.auditoria;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Utilitários de anonimização para a auditoria via log: nenhum PII (e-mail,
 * token de sessão) deve aparecer em texto plano nos logs.
 *
 * <ul>
 *   <li>{@link #mascaraEmail(String)} — máscara determinística legível
 *       ({@code vinicius@gmail.com} → {@code vi***@gmail.com});</li>
 *   <li>{@link #hmacEmail(String, String)} / {@link #hmac(String, String)} —
 *       HMAC-SHA256 hexadecimal determinístico (mesma chave → mesmo hash),
 *       usado para correlacionar eventos sem expor o valor original
 *       (e-mail normalizado e token de sessão, respectivamente).</li>
 * </ul>
 */
public final class AnonimizadorAuditoria {

    private static final String ALGORITMO = "HmacSHA256";

    private AnonimizadorAuditoria() {
    }

    /**
     * Mascara o e-mail preservando os dois primeiros caracteres do local-part
     * e o domínio ({@code vi***@gmail.com}). E-mails sem {@code @} são
     * mascarados como {@code ab***}. Nunca lança exceção por formato.
     */
    public static String mascaraEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String normalizado = email.trim();
        int indiceArroba = normalizado.indexOf('@');
        if (indiceArroba < 0) {
            return prefixo(normalizado) + "***";
        }
        String local = normalizado.substring(0, indiceArroba);
        String dominio = normalizado.substring(indiceArroba); // inclui o @
        return prefixo(local) + "***" + dominio;
    }

    /** HMAC-SHA256 hexadecimal do e-mail normalizado (trim + minúsculas). */
    public static String hmacEmail(String email, String segredo) {
        return hmac(email.trim().toLowerCase(Locale.ROOT), segredo);
    }

    /** HMAC-SHA256 hexadecimal determinístico de {@code valor} com a chave dada. */
    public static String hmac(String valor, String segredo) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO);
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), ALGORITMO));
            byte[] hash = mac.doFinal(valor.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexadecimal = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hexadecimal.append(Character.forDigit((b >> 4) & 0xF, 16));
                hexadecimal.append(Character.forDigit(b & 0xF, 16));
            }
            return hexadecimal.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao calcular HMAC para auditoria.", e);
        }
    }

    private static String prefixo(String valor) {
        return valor.substring(0, Math.min(2, valor.length()));
    }
}