package io.github.viniciusocker.scheduler.comum.seguranca;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String CHAVE_VALIDA = "a".repeat(32);

    @Test
    @DisplayName("Deve gerar e validar token JWT corretamente com configuracoes validas")
    void deveGerarEExtrairUsuarioIdDoToken() {
        JwtService jwtService = new JwtService(CHAVE_VALIDA, 14400L);
        UUID usuarioId = UUID.randomUUID();

        String token = jwtService.gerarToken(usuarioId, Set.of(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN));

        assertNotNull(token);
        assertEquals(14400L, jwtService.getExpiracaoSegundos());
        assertEquals(usuarioId, jwtService.extrairUsuarioId(token));
        List<String> papeis = jwtService.extrairPapeis(token);
        assertTrue(papeis.contains("USUARIO"));
        assertTrue(papeis.contains("SYSADMIN"));
    }

    @Test
    @DisplayName("Deve gerar chave aleatoria e aplicar expiracao padrao de 1 hora quando parametros forem nulos")
    void deveUsarFallbacksQuandoParametrosForemNulos() {
        JwtService jwtService = new JwtService(null, null);
        UUID usuarioId = UUID.randomUUID();

        String token = jwtService.gerarToken(usuarioId, Set.of(PapelGlobal.USUARIO));

        assertEquals(3600L, jwtService.getExpiracaoSegundos());
        assertEquals(usuarioId, jwtService.extrairUsuarioId(token));
        assertEquals(List.of("USUARIO"), jwtService.extrairPapeis(token));
    }

    @Test
    @DisplayName("Deve gerar chave aleatoria quando secret-key estiver em branco")
    void deveGerarChaveAleatoriaQuandoChaveEmBranco() {
        JwtService jwtService = new JwtService("   ", 7200L);
        UUID usuarioId = UUID.randomUUID();

        String token = jwtService.gerarToken(usuarioId, Set.of(PapelGlobal.USUARIO));

        assertEquals(usuarioId, jwtService.extrairUsuarioId(token));
    }

    @Test
    @DisplayName("Deve lancar erro fatal quando secret-key tiver menos de 32 bytes ou mais de 128 bytes")
    void deveFalharQuandoTamanhoDaChaveForInvalido() {
        String chaveCurta = "a".repeat(31);
        String chaveLonga = "a".repeat(129);

        assertThrows(IllegalArgumentException.class, () -> new JwtService(chaveCurta, 3600L));
        assertThrows(IllegalArgumentException.class, () -> new JwtService(chaveLonga, 3600L));
    }

    @Test
    @DisplayName("Deve aceitar exatamente os limites de tamanho da secret-key (32 e 128 bytes)")
    void deveAceitarLimitesDeTamanhoDaChave() {
        assertDoesNotThrow(() -> new JwtService("a".repeat(32), 3600L));
        assertDoesNotThrow(() -> new JwtService("a".repeat(128), 3600L));
    }

    @Test
    @DisplayName("Deve lancar erro fatal quando expiracao for menor que 1 hora (3600s) ou maior que 4 horas (14400s)")
    void deveFalharQuandoExpiracaoForaDaJanelaPermitida() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService(CHAVE_VALIDA, 3599L));
        assertThrows(IllegalArgumentException.class, () -> new JwtService(CHAVE_VALIDA, 0L));
        assertThrows(IllegalArgumentException.class, () -> new JwtService(CHAVE_VALIDA, -100L));
        assertThrows(IllegalArgumentException.class, () -> new JwtService(CHAVE_VALIDA, 14401L));
    }

    @Test
    @DisplayName("Deve rejeitar token assinado com outra chave secreta")
    void deveRejeitarTokenComAssinaturaInvalida() {
        JwtService servicoOrigem = new JwtService("a".repeat(32), 3600L);
        JwtService servicoDestino = new JwtService("b".repeat(32), 3600L);

        String token = servicoOrigem.gerarToken(UUID.randomUUID(), Set.of(PapelGlobal.USUARIO));

        assertThrows(SignatureException.class, () -> servicoDestino.extrairUsuarioId(token));
    }

    @Test
    @DisplayName("Deve rejeitar token expirado")
    void deveRejeitarTokenExpirado() {
        JwtService jwtService = new JwtService(CHAVE_VALIDA, 3600L);
        Instant passado = Instant.now().minusSeconds(60);

        String tokenExpirado = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .issuedAt(Date.from(passado.minusSeconds(3600)))
                .expiration(Date.from(passado))
                .signWith(Keys.hmacShaKeyFor(CHAVE_VALIDA.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThrows(ExpiredJwtException.class, () -> jwtService.extrairUsuarioId(tokenExpirado));
    }

    @Test
    @DisplayName("Deve retornar lista vazia quando token nao contiver claim papeis")
    void deveRetornarListaVaziaQuandoTokenSemClaimPapeis() {
        JwtService jwtService = new JwtService(CHAVE_VALIDA, 3600L);
        Instant agora = Instant.now();

        String tokenSemPapeis = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .issuedAt(Date.from(agora))
                .expiration(Date.from(agora.plusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(CHAVE_VALIDA.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertTrue(jwtService.extrairPapeis(tokenSemPapeis).isEmpty());
    }
}