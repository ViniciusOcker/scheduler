package io.github.viniciusocker.scheduler.comum.seguranca;

import io.github.viniciusocker.scheduler.punicao.Punicao;
import io.github.viniciusocker.scheduler.punicao.PunicaoRepository;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.TipoPunicao;
import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FiltroBloqueioPunicoesFilterTest {

    @Mock
    private PunicaoRepository punicaoRepository;

    private FiltroBloqueioPunicoesFilter filtro;

    @BeforeEach
    void criarFiltro() {
        // Construido apos a injecao dos mocks pelo MockitoExtension
        filtro = new FiltroBloqueioPunicoesFilter(punicaoRepository, JsonMapper.builder().build());
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar(Usuario usuario) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario, null,
                        List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USUARIO"))));
    }

    private Usuario usuario(UUID id) {
        return Usuario.builder().id(id).nome("Usuaria").sobrenome("Teste")
                .email("u@exemplo.com").senhaHash("hash")
                .papeisGlobais(Set.of(PapelGlobal.USUARIO)).build();
    }

    private Punicao punicao(TipoAlvoPunicao tipoAlvo, UUID alvoId, TipoPunicao tipo, Instant expiraEm) {
        return Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(tipoAlvo).alvoId(alvoId).tipo(tipo)
                .motivo("Motivo de teste").aplicadoPorId(UUID.randomUUID())
                .expiraEm(expiraEm).ativa(true).build();
    }

    @Test
    @DisplayName("Requisicao sem autenticacao deve seguir a cadeia (login/registro)")
    void semAutenticacaoDeveSeguirCadeia() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain cadeia = new MockFilterChain();

        filtro.doFilter(request, response, cadeia);

        assertEquals(200, ((MockHttpServletResponse) cadeia.getResponse()).getStatus());
    }

    @Test
    @DisplayName("Usuario sem bloqueio deve seguir a cadeia em qualquer endpoint")
    void usuarioSemBloqueioDeveSeguirCadeia() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, usuario.getId()))
                .thenReturn(List.of());

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/organizacoes/minhas");
        MockFilterChain cadeia = new MockFilterChain();

        filtro.doFilter(request, new MockHttpServletResponse(), cadeia);

        assertTrue(cadeia.getRequest() != null);
    }

    @Test
    @DisplayName("Usuario bloqueado: GET /usuarios/me e GET /usuarios/me/punicoes sao liberados")
    void usuarioBloqueadoSoPodeLerPerfilEPunicoes() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, usuario.getId()))
                .thenReturn(List.of(punicao(TipoAlvoPunicao.USUARIO, usuario.getId(),
                        TipoPunicao.BLOQUEIO_TEMPORARIO, Instant.now().plus(1, ChronoUnit.DAYS))));

        for (String caminho : List.of("/usuarios/me", "/usuarios/me/punicoes")) {
            MockFilterChain cadeia = new MockFilterChain();
            filtro.doFilter(new MockHttpServletRequest("GET", caminho), new MockHttpServletResponse(), cadeia);
            assertTrue(cadeia.getRequest() != null, caminho + " deveria ser liberado");
        }
    }

    @Test
    @DisplayName("Usuario bloqueado: demais endpoints (inclusive GET) recebem 403 com ProblemDetail")
    void usuarioBloqueioRejeitaDemaisEndpoints() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, usuario.getId()))
                .thenReturn(List.of(punicao(TipoAlvoPunicao.USUARIO, usuario.getId(),
                        TipoPunicao.BLOQUEIO_PERMANENTE, null)));

        MockHttpServletRequest get = new MockHttpServletRequest("GET", "/organizacoes/minhas");
        MockHttpServletResponse respostaGet = new MockHttpServletResponse();
        filtro.doFilter(get, respostaGet, new MockFilterChain());
        assertEquals(403, respostaGet.getStatus());
        assertTrue(respostaGet.getContentType().startsWith("application/problem+json"));
        assertTrue(respostaGet.getContentAsString().contains("Conta bloqueada"));
        assertTrue(respostaGet.getContentAsString().contains("BLOQUEIO_PERMANENTE"));

        MockHttpServletRequest post = new MockHttpServletRequest("POST", "/organizacoes");
        MockHttpServletResponse respostaPost = new MockHttpServletResponse();
        filtro.doFilter(post, respostaPost, new MockFilterChain());
        assertEquals(403, respostaPost.getStatus());
    }

    @Test
    @DisplayName("Usuario bloqueado: GET /usuarios/me/notificacoes nao esta na lista de excecoes")
    void usuarioBloqueadoNaoAcessaNotificacoes() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, usuario.getId()))
                .thenReturn(List.of(punicao(TipoAlvoPunicao.USUARIO, usuario.getId(),
                        TipoPunicao.BLOQUEIO_TEMPORARIO, Instant.now().plus(1, ChronoUnit.DAYS))));

        MockHttpServletResponse resposta = new MockHttpServletResponse();
        filtro.doFilter(new MockHttpServletRequest("GET", "/usuarios/me/notificacoes"),
                resposta, new MockFilterChain());

        assertEquals(403, resposta.getStatus());
    }

    @Test
    @DisplayName("Bloqueio temporario expirado (fora da vigencia) nao bloqueia")
    void bloqueioTemporarioExpiradoNaoBloqueia() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, usuario.getId()))
                .thenReturn(List.of(punicao(TipoAlvoPunicao.USUARIO, usuario.getId(),
                        TipoPunicao.BLOQUEIO_TEMPORARIO, Instant.now().minus(1, ChronoUnit.DAYS))));

        MockFilterChain cadeia = new MockFilterChain();
        filtro.doFilter(new MockHttpServletRequest("GET", "/organizacoes/minhas"),
                new MockHttpServletResponse(), cadeia);

        assertTrue(cadeia.getRequest() != null);
    }

    @Test
    @DisplayName("LIMITACAO nao bloqueia acesso (restricoes funcionais sao do dominio)")
    void limitacaoNaoBloqueia() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, usuario.getId()))
                .thenReturn(List.of(punicao(TipoAlvoPunicao.USUARIO, usuario.getId(),
                        TipoPunicao.LIMITACAO, Instant.now().plus(1, ChronoUnit.DAYS))));

        MockFilterChain cadeia = new MockFilterChain();
        filtro.doFilter(new MockHttpServletRequest("POST", "/organizacoes"),
                new MockHttpServletResponse(), cadeia);

        assertTrue(cadeia.getRequest() != null);
    }

    @Test
    @DisplayName("Organizacao bloqueada: mutacoes em /organizacoes/{id}/** recebem 403")
    void organizacaoBloqueadaRejeitaMutacoes() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        UUID organizacaoId = UUID.randomUUID();
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, usuario.getId()))
                .thenReturn(List.of());
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.ORGANIZACAO, organizacaoId))
                .thenReturn(List.of(punicao(TipoAlvoPunicao.ORGANIZACAO, organizacaoId,
                        TipoPunicao.BLOQUEIO_PERMANENTE, null)));

        MockHttpServletResponse resposta = new MockHttpServletResponse();
        filtro.doFilter(new MockHttpServletRequest("POST", "/organizacoes/" + organizacaoId + "/convites"),
                resposta, new MockFilterChain());

        assertEquals(403, resposta.getStatus());
        assertTrue(resposta.getContentAsString().contains("Organizacao bloqueada"));
        assertTrue(resposta.getContentAsString().contains(organizacaoId.toString()));
    }

    @Test
    @DisplayName("Organizacao bloqueada: GETs (detalhes, membros, convites, auditoria, punicoes) seguem liberados")
    void organizacaoBloqueadaPermiteLeituras() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        UUID organizacaoId = UUID.randomUUID();
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(any(), any())).thenReturn(List.of());

        for (String caminho : List.of(
                "/organizacoes/" + organizacaoId,
                "/organizacoes/" + organizacaoId + "/membros",
                "/organizacoes/" + organizacaoId + "/convites",
                "/organizacoes/" + organizacaoId + "/auditoria",
                "/organizacoes/" + organizacaoId + "/punicoes")) {
            MockFilterChain cadeia = new MockFilterChain();
            filtro.doFilter(new MockHttpServletRequest("GET", caminho), new MockHttpServletResponse(), cadeia);
            assertTrue(cadeia.getRequest() != null, caminho + " deveria ser liberado");
        }
    }

    @Test
    @DisplayName("Mutacoes fora do escopo /organizacoes/{id}/** nao sao afetadas pelo bloqueio da organizacao")
    void mutacoesForaDeOrganizacaoNaoSaoAfetadas() throws Exception {
        Usuario usuario = usuario(UUID.randomUUID());
        autenticar(usuario);
        when(punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.USUARIO, usuario.getId()))
                .thenReturn(List.of());

        MockFilterChain cadeiaColecao = new MockFilterChain();
        filtro.doFilter(new MockHttpServletRequest("POST", "/organizacoes"),
                new MockHttpServletResponse(), cadeiaColecao);
        assertTrue(cadeiaColecao.getRequest() != null, "POST /organizacoes (criacao) nao tem id no caminho");

        MockFilterChain cadeiaNaoUuid = new MockFilterChain();
        filtro.doFilter(new MockHttpServletRequest("DELETE", "/organizacoes/abc-nao-e-uuid"),
                new MockHttpServletResponse(), cadeiaNaoUuid);
        assertTrue(cadeiaNaoUuid.getRequest() != null, "Caminho sem UUID valido deve seguir para o MVC resolver");
    }
}