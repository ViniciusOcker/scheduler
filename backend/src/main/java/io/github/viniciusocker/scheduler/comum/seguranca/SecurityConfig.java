package io.github.viniciusocker.scheduler.comum.seguranca;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final FiltroBloqueioPunicoesFilter filtroBloqueioPunicoesFilter;
    private final List<String> allowedOrigins;
    @Value("${springdoc.swagger-ui.enabled:false}")
    private boolean swaggerEnabled;
    @Value("${spring.h2.console.enabled:false}")
    private boolean h2ConsoleEnabled;

    public SecurityConfig(
            JwtAuthFilter jwtAuthFilter,
            FiltroBloqueioPunicoesFilter filtroBloqueioPunicoesFilter,
            @Value("${security.cors.allowed-origins:http://localhost:5173}") List<String> allowedOrigins) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.filtroBloqueioPunicoesFilter = filtroBloqueioPunicoesFilter;
        this.allowedOrigins = allowedOrigins;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        if (h2ConsoleEnabled) {
            http.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
        }
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/admin/organizacoes/*/restaurar").hasAnyRole("SYSADMIN", "OPERADOR");
                    // IAM embutido (temporario): renomeacao de organizacao sem AUDITOR
                    auth.requestMatchers(HttpMethod.PATCH, "/admin/organizacoes/*").hasAnyRole("SYSADMIN", "OPERADOR");
                    auth.requestMatchers("/admin/organizacoes/**").hasAnyRole("SYSADMIN", "OPERADOR", "AUDITOR");
                    // IAM embutido (temporario): criacao/edicao de usuarios sem AUDITOR;
                    // gestao de papeis globais restrita a SYSADMIN. Especificos antes
                    // do wildcard /admin/usuarios/** (que mantem AUDITOR para leitura).
                    auth.requestMatchers(HttpMethod.POST, "/admin/usuarios").hasAnyRole("SYSADMIN", "OPERADOR");
                    auth.requestMatchers(HttpMethod.PATCH, "/admin/usuarios/*/papeis").hasRole("SYSADMIN");
                    auth.requestMatchers(HttpMethod.PATCH, "/admin/usuarios/*").hasAnyRole("SYSADMIN", "OPERADOR");
                    auth.requestMatchers("/admin/usuarios/**").hasAnyRole("SYSADMIN", "OPERADOR", "AUDITOR");
                    auth.requestMatchers("/admin/punicoes/**").hasAnyRole("SYSADMIN", "OPERADOR");
                    auth.requestMatchers("/admin/sistema/**").hasRole("SYSADMIN");
                    // Observabilidade: health e Prometheus são públicos para a rede
                    // interna de observabilidade (Prometheus/Loki no infra-stab);
                    // demais endpoints do Actuator exigem SYSADMIN. Em produção,
                    // restrinja /actuator/prometheus por rede/proxy (ver docs).
                    auth.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
                    auth.requestMatchers("/actuator/prometheus").permitAll();
                    auth.requestMatchers("/actuator/**").hasRole("SYSADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/auth/registrar", "/auth/login").permitAll();
                    if (h2ConsoleEnabled) {
                        auth.requestMatchers("/h2-console/**").permitAll();
                    }
                    if (swaggerEnabled) {
                        auth.requestMatchers(
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**"
                        ).permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                // Enforcement de punicoes ativas (bloqueio de usuario e modo somente
                // leitura de organizacao) — precisa do SecurityContext preenchido pelo
                // JwtAuthFilter, portanto registrada imediatamente apos ele.
                .addFilterAfter(filtroBloqueioPunicoesFilter, JwtAuthFilter.class)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("Location"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}