package io.github.viniciusocker.scheduler.comum.seguranca;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
public class JwtService {

    public static final int TAMANHO_MINIMO_CHAVE_BYTES = 32;
    public static final int TAMANHO_MAXIMO_CHAVE_BYTES = 128;
    public static final long EXPIRACAO_PADRAO_SEGUNDOS = 3600L;  // 1 hora
    public static final long EXPIRACAO_MINIMA_SEGUNDOS = 3600L;  // 1 hora
    public static final long EXPIRACAO_MAXIMA_SEGUNDOS = 14400L; // 4 horas

    private final SecretKey chaveSecreta;

    @Getter
    private final long expiracaoSegundos;

    public JwtService(
            @Value("${security.jwt.secret-key:#{null}}") String secretKey,
            @Value("${security.jwt.expiration-seconds:#{null}}") Long expirationSeconds) {
        this.chaveSecreta = resolverChaveSecreta(secretKey);
        this.expiracaoSegundos = resolverExpiracao(expirationSeconds);
    }

    private SecretKey resolverChaveSecreta(String secretKey) {
        if (secretKey == null || secretKey.isBlank()) {
            log.warn("security.jwt.secret-key nao definida. Gerando chave aleatoria em memoria (tokens serao invalidados ao reiniciar).");
            return Jwts.SIG.HS256.key().build();
        }

        byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < TAMANHO_MINIMO_CHAVE_BYTES || keyBytes.length > TAMANHO_MAXIMO_CHAVE_BYTES) {
            throw new IllegalArgumentException(String.format(
                    "security.jwt.secret-key invalida: deve ter entre %d e %d bytes (atual: %d)",
                    TAMANHO_MINIMO_CHAVE_BYTES, TAMANHO_MAXIMO_CHAVE_BYTES, keyBytes.length
            ));
        }

        return Keys.hmacShaKeyFor(keyBytes);
    }

    private long resolverExpiracao(Long expirationSeconds) {
        if (expirationSeconds == null) {
            log.info("security.jwt.expiration-seconds nao definida. Usando padrao de {} segundos (1 hora).", EXPIRACAO_PADRAO_SEGUNDOS);
            return EXPIRACAO_PADRAO_SEGUNDOS;
        }

        if (expirationSeconds < EXPIRACAO_MINIMA_SEGUNDOS || expirationSeconds > EXPIRACAO_MAXIMA_SEGUNDOS) {
            throw new IllegalArgumentException(String.format(
                    "security.jwt.expiration-seconds invalida: deve estar entre %d (1h) e %d (4h) segundos (atual: %d)",
                    EXPIRACAO_MINIMA_SEGUNDOS, EXPIRACAO_MAXIMA_SEGUNDOS, expirationSeconds
            ));
        }

        return expirationSeconds;
    }

    public String gerarToken(UUID usuarioId, Set<PapelGlobal> papeis) {
        Instant agora = Instant.now();
        List<String> nomesPapeis = papeis.stream()
                .map(Enum::name)
                .toList();

        return Jwts.builder()
                .subject(usuarioId.toString())
                .claim("papeis", nomesPapeis)
                .issuedAt(Date.from(agora))
                .expiration(Date.from(agora.plusSeconds(expiracaoSegundos)))
                .signWith(chaveSecreta)
                .compact();
    }

    @SuppressWarnings("unchecked")
    public List<String> extrairPapeis(String token) {
        List<String> papeis = extrairClaims(token).get("papeis", List.class);
        return papeis != null ? papeis : List.of();
    }

    public UUID extrairUsuarioId(String token) {
        return UUID.fromString(extrairClaims(token).getSubject());
    }

    private Claims extrairClaims(String token) {
        return Jwts.parser()
                .verifyWith(chaveSecreta)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}