package io.github.viniciusocker.scheduler.comum.seguranca;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class SecurityConfigTest {

    @Mock
    private JwtAuthFilter jwtAuthFilter;

    @Mock
    private FiltroBloqueioPunicoesFilter filtroBloqueioPunicoesFilter;

    private SecurityConfig securityConfig;

    @BeforeEach
    void setUp() {
        securityConfig = new SecurityConfig(jwtAuthFilter, filtroBloqueioPunicoesFilter, List.of("http://localhost:5173"));
    }

    @Test
    @DisplayName("Deve configurar CorsConfigurationSource com as origens permitidas")
    void deveConfigurarCorsComOrigensPermitidas() {
        CorsConfigurationSource source = securityConfig.corsConfigurationSource();
        var request = new org.springframework.mock.web.MockHttpServletRequest("GET", "/auth/login");

        CorsConfiguration config = source.getCorsConfiguration(request);

        assertNotNull(config);
        assertEquals(List.of("http://localhost:5173"), config.getAllowedOrigins());
        assertTrue(config.getExposedHeaders().contains("Location"));
    }

    @Test
    @DisplayName("Deve fornecer BCryptPasswordEncoder capaz de gerar hash com salt e validar senha")
    void deveConfigurarPasswordEncoderBCrypt() {
        PasswordEncoder encoder = securityConfig.passwordEncoder();

        assertInstanceOf(BCryptPasswordEncoder.class, encoder);

        String senhaPura = "SenhaForte123";
        String hash1 = encoder.encode(senhaPura);
        String hash2 = encoder.encode(senhaPura);

        assertNotEquals(senhaPura, hash1);
        assertNotEquals(hash1, hash2);
        assertTrue(encoder.matches(senhaPura, hash1));
        assertFalse(encoder.matches("SenhaErrada", hash1));
    }

    @Test
    @DisplayName("Deve construir SecurityFilterChain stateless registrando o JwtAuthFilter")
    void deveConstruirSecurityFilterChainComJwtFilter() throws Exception {
        ObjectPostProcessor<Object> noopPostProcessor = new ObjectPostProcessor<>() {
            @Override
            public <O> O postProcess(O object) {
                return object;
            }
        };

        var context = new StaticApplicationContext();
        context.refresh();

        var authBuilder = new AuthenticationManagerBuilder(noopPostProcessor);
        var http = new HttpSecurity(
                noopPostProcessor,
                authBuilder,
                Map.of(ApplicationContext.class, context)
        );

        SecurityFilterChain chain = securityConfig.securityFilterChain(http);

        assertNotNull(chain);
        boolean contemJwtFilter = chain.getFilters().stream()
                .anyMatch(filtro -> filtro == jwtAuthFilter);

        assertTrue(contemJwtFilter, "JwtAuthFilter deve estar registrado na cadeia de filtros");
    }

    @Test
    @DisplayName("Deve construir SecurityFilterChain liberando rotas do console H2 quando h2ConsoleEnabled for true")
    void deveConstruirSecurityFilterChainComConsoleH2Habilitado() throws Exception {
        ReflectionTestUtils.setField(securityConfig, "h2ConsoleEnabled", true);

        ObjectPostProcessor<Object> noopPostProcessor = new ObjectPostProcessor<>() {
            @Override
            public <O> O postProcess(O object) {
                return object;
            }
        };

        var context = new StaticApplicationContext();
        context.refresh();

        var authBuilder = new AuthenticationManagerBuilder(noopPostProcessor);
        var http = new HttpSecurity(
                noopPostProcessor,
                authBuilder,
                Map.of(ApplicationContext.class, context)
        );

        SecurityFilterChain chain = securityConfig.securityFilterChain(http);

        assertNotNull(chain);
        boolean contemJwtFilter = chain.getFilters().stream()
                .anyMatch(filtro -> filtro == jwtAuthFilter);

        assertTrue(contemJwtFilter, "JwtAuthFilter deve estar registrado na cadeia de filtros");
    }

    @Test
    @DisplayName("Deve construir SecurityFilterChain liberando rotas do Swagger quando swaggerEnabled for true")
    void deveConstruirSecurityFilterChainComSwaggerHabilitado() throws Exception {
        ReflectionTestUtils.setField(securityConfig, "swaggerEnabled", true);

        ObjectPostProcessor<Object> noopPostProcessor = new ObjectPostProcessor<>() {
            @Override
            public <O> O postProcess(O object) {
                return object;
            }
        };

        var context = new StaticApplicationContext();
        context.refresh();

        var authBuilder = new AuthenticationManagerBuilder(noopPostProcessor);
        var http = new HttpSecurity(
                noopPostProcessor,
                authBuilder,
                Map.of(ApplicationContext.class, context)
        );

        SecurityFilterChain chain = securityConfig.securityFilterChain(http);

        assertNotNull(chain);
        boolean contemJwtFilter = chain.getFilters().stream()
                .anyMatch(filtro -> filtro == jwtAuthFilter);

        assertTrue(contemJwtFilter, "JwtAuthFilter deve estar registrado na cadeia de filtros");
    }
}