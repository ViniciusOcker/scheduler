package io.github.viniciusocker.scheduler.comum.seguranca;

import io.github.viniciusocker.scheduler.punicao.Punicao;
import io.github.viniciusocker.scheduler.punicao.PunicaoRepository;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.TipoPunicao;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Filtro central de enforcement de punicoes ativas, executado apos o
 * {@link JwtAuthFilter} (SecurityContext preenchido). Regras:
 *
 * <ul>
 *   <li><b>Usuario bloqueado</b> (BLOQUEIO_TEMPORARIO/BLOQUEIO_PERMANENTE vigente):
 *       permite apenas login (nao autenticado, fora deste filtro), GET do proprio
 *       perfil ({@code /usuarios/me}) e GET das proprias punicoes
 *       ({@code /usuarios/me/punicoes}); qualquer outro endpoint autenticado recebe
 *       403 com ProblemDetail indicando o bloqueio.</li>
 *   <li><b>Organizacao bloqueada</b> (BLOQUEIO_TEMPORARIO/BLOQUEIO_PERMANENTE
 *       vigente): modo somente leitura — todas as mutacoes (POST/PUT/PATCH/DELETE)
 *       em {@code /organizacoes/{organizacaoId/**}} recebem 403; GETs seguem
 *       liberados (detalhes, membros, convites, auditoria, punicoes).</li>
 * </ul>
 *
 * <p>Limitacoes funcionais (LIMITACAO) continuam no dominio
 * ({@code PunicaoService.validarRestricao} nos endpoints mapeados); este filtro
 * cobre os bloqueios, que sao transversais a todos os endpoints.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FiltroBloqueioPunicoesFilter extends OncePerRequestFilter {

    private static final Pattern CAMINHO_ORGANIZACAO = Pattern.compile(
            "^/organizacoes/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})(/.*)?$");

    private static final Set<String> CAMINHOS_LIVRES_USUARIO_BLOQUEADO = Set.of(
            "/usuarios/me",
            "/usuarios/me/punicoes");

    private static final Set<String> METODOS_MUTACAO = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final PunicaoRepository punicaoRepository;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Usuario usuario)) {
            filterChain.doFilter(request, response);
            return;
        }

        String caminho = caminhoNormalizado(request);

        Optional<Punicao> bloqueioUsuario = bloqueioAtivo(TipoAlvoPunicao.USUARIO, usuario.getId());
        if (bloqueioUsuario.isPresent()) {
            boolean caminhoLiberado = "GET".equalsIgnoreCase(request.getMethod())
                    && CAMINHOS_LIVRES_USUARIO_BLOQUEADO.contains(caminho);
            if (!caminhoLiberado) {
                log.info("[ENFORCEMENT] Usuario bloqueado {} tentou {} {}",
                        usuario.getId(), request.getMethod(), caminho);
                responderBloqueioUsuario(response, bloqueioUsuario.get());
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        if (METODOS_MUTACAO.contains(request.getMethod().toUpperCase())) {
            Optional<UUID> organizacaoId = extrairIdOrganizacao(caminho);
            if (organizacaoId.isPresent()) {
                Optional<Punicao> bloqueioOrganizacao =
                        bloqueioAtivo(TipoAlvoPunicao.ORGANIZACAO, organizacaoId.get());
                if (bloqueioOrganizacao.isPresent()) {
                    aoDetectarBloqueioOrganizacao(organizacaoId.get(), bloqueioOrganizacao.get());
                    responderBloqueioOrganizacao(response, bloqueioOrganizacao.get(), organizacaoId.get());
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Ponto de extensao do modo somente leitura da organizacao. Quando o modulo de
     * Agendamentos existir, este hook deve cancelar todos os agendamentos futuros da
     * organizacao bloqueada e desabilitar novos agendamentos (ver TODO).
     */
    private void aoDetectarBloqueioOrganizacao(UUID organizacaoId, Punicao bloqueio) {
        log.warn("[ENFORCEMENT] Organizacao {} em modo somente leitura por bloqueio {} (motivo: {})",
                organizacaoId, bloqueio.getTipo(), bloqueio.getMotivo());
        // TODO(modulo-agendamentos): cancelar agendamentos futuros e desabilitar novos
        // agendamentos para a organizacao bloqueada (BLOQUEIO_TEMPORARIO ate a expiracao
        // ou BLOQUEIO_PERMANENTE enquanto o bloqueio vigorar).
    }

    private Optional<Punicao> bloqueioAtivo(TipoAlvoPunicao tipoAlvo, UUID alvoId) {
        Instant agora = Instant.now();
        return punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(tipoAlvo, alvoId).stream()
                .filter(p -> p.getTipo() == TipoPunicao.BLOQUEIO_TEMPORARIO
                        || p.getTipo() == TipoPunicao.BLOQUEIO_PERMANENTE)
                .filter(p -> p.estaVigente(agora))
                .findFirst();
    }

    private String caminhoNormalizado(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isBlank() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private Optional<UUID> extrairIdOrganizacao(String caminho) {
        Matcher matcher = CAMINHO_ORGANIZACAO.matcher(caminho);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(matcher.group(1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private void responderBloqueioUsuario(HttpServletResponse response, Punicao bloqueio) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                "Sua conta esta com bloqueio ativo (" + bloqueio.getTipo() + "): " + bloqueio.getMotivo());
        problem.setType(URI.create("urn:scheduler:erro:conta-bloqueada"));
        problem.setTitle("Conta bloqueada");
        problem.setProperty("timestamp", Instant.now());
        problem.setProperty("tipoBloqueio", bloqueio.getTipo().name());
        problem.setProperty("motivo", bloqueio.getMotivo());
        problem.setProperty("expiraEm", bloqueio.getExpiraEm());
        escreverProblem(response, problem);
    }

    private void responderBloqueioOrganizacao(
            HttpServletResponse response, Punicao bloqueio, UUID organizacaoId) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                "Organizacao em modo somente leitura por bloqueio ativo (" + bloqueio.getTipo() + "): "
                        + bloqueio.getMotivo());
        problem.setType(URI.create("urn:scheduler:erro:organizacao-bloqueada"));
        problem.setTitle("Organizacao bloqueada");
        problem.setProperty("timestamp", Instant.now());
        problem.setProperty("tipoBloqueio", bloqueio.getTipo().name());
        problem.setProperty("motivo", bloqueio.getMotivo());
        problem.setProperty("expiraEm", bloqueio.getExpiraEm());
        problem.setProperty("organizacaoId", organizacaoId.toString());
        escreverProblem(response, problem);
    }

    private void escreverProblem(HttpServletResponse response, ProblemDetail problem) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(problem));
    }
}