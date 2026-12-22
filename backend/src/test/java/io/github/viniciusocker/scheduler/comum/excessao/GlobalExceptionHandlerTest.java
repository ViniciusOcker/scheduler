package io.github.viniciusocker.scheduler.comum.excessao;

import io.github.viniciusocker.scheduler.comum.excecao.GlobalExceptionHandler;
import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;
import io.github.viniciusocker.scheduler.organizacao.excecao.OperacaoOrganizacaoInvalidaException;
import io.github.viniciusocker.scheduler.organizacao.excecao.OrganizacaoNaoEncontradaException;
import io.github.viniciusocker.scheduler.organizacao.excecao.PermissaoOrganizacaoNegadaException;
import io.github.viniciusocker.scheduler.punicao.excecao.AlvoPunidoException;
import io.github.viniciusocker.scheduler.punicao.excecao.PunicaoInvalidaException;
import io.github.viniciusocker.scheduler.usuario.excecao.CredenciaisInvalidasException;
import io.github.viniciusocker.scheduler.usuario.excecao.EmailJaCadastradoException;
import io.github.viniciusocker.scheduler.usuario.excecao.UsuarioInativoOuBloqueadoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.lang.reflect.Method;
import java.net.URI;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 409 Conflict para EmailJaCadastradoException")
    void deveTratarEmailJaCadastrado() {
        var ex = new EmailJaCadastradoException("sofia@exemplo.com");

        ProblemDetail problem = handler.tratarEmailJaCadastrado(ex);

        assertEquals(HttpStatus.CONFLICT.value(), problem.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:email-ja-cadastrado"), problem.getType());
        assertEquals("E-mail ja cadastrado", problem.getTitle());
        assertTrue(problem.getDetail().contains("sofia@exemplo.com"));
        assertNotNull(problem.getProperties().get("timestamp"));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 401 Unauthorized para CredenciaisInvalidasException")
    void deveTratarCredenciaisInvalidas() {
        var ex = new CredenciaisInvalidasException();

        ProblemDetail problem = handler.tratarCredenciaisInvalidas(ex);

        assertEquals(HttpStatus.UNAUTHORIZED.value(), problem.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:credenciais-invalidas"), problem.getType());
        assertEquals("Credenciais invalidas", problem.getTitle());
        assertEquals("E-mail ou senha invalidos", problem.getDetail());
        assertNotNull(problem.getProperties().get("timestamp"));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 403 Forbidden para UsuarioInativoOuBloqueadoException")
    void deveTratarUsuarioInativoOuBloqueado() {
        var ex = new UsuarioInativoOuBloqueadoException();

        ProblemDetail problem = handler.tratarUsuarioInativoOuBloqueado(ex);

        assertEquals(HttpStatus.FORBIDDEN.value(), problem.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:usuario-inativo-ou-bloqueado"), problem.getType());
        assertEquals("Acesso bloqueado", problem.getTitle());
        assertNotNull(problem.getProperties().get("timestamp"));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 422 Unprocessable Entity para NegocioException generica")
    void deveTratarNegocioGenerico() {
        var ex = new NegocioException("Regra especifica violada") {};

        ProblemDetail problem = handler.tratarNegocioGenerico(ex);

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY.value(), problem.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:regra-negocio"), problem.getType());
        assertEquals("Regra especifica violada", problem.getDetail());
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 400 Bad Request com mapa de erros por campo na validacao")
    void deveTratarValidacaoCampos() throws NoSuchMethodException {
        var bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "email", "E-mail invalido"));
        bindingResult.addError(new FieldError("request", "email", "Segundo erro ignorado pelo putIfAbsent"));
        bindingResult.addError(new FieldError("request", "senha", "Senha obrigatoria"));

        Method metodoDummy = GlobalExceptionHandlerTest.class.getDeclaredMethod("metodoDummy", String.class);
        var parameter = new MethodParameter(metodoDummy, 0);
        var ex = new MethodArgumentNotValidException(parameter, bindingResult);

        ProblemDetail problem = handler.tratarValidacaoCampos(ex);

        assertEquals(HttpStatus.BAD_REQUEST.value(), problem.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:validacao"), problem.getType());
        assertEquals("Dados de entrada invalidos", problem.getTitle());

        @SuppressWarnings("unchecked")
        Map<String, String> erros = (Map<String, String>) problem.getProperties().get("erros");
        assertNotNull(erros);
        assertEquals(2, erros.size());
        assertEquals("E-mail invalido", erros.get("email"));
        assertEquals("Senha obrigatoria", erros.get("senha"));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 400 Bad Request quando JSON da requisicao for ilegivel")
    void deveTratarJsonMalformado() {
        var ex = new HttpMessageNotReadableException("JSON invalido", mock(HttpInputMessage.class));

        ProblemDetail problem = handler.tratarJsonMalformado(ex);

        assertEquals(HttpStatus.BAD_REQUEST.value(), problem.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:requisicao-invalida"), problem.getType());
        assertEquals("Corpo da requisicao invalido", problem.getTitle());
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 500 Internal Server Error sem expor detalhes internos")
    void deveTratarErroInesperado() {
        var ex = new NullPointerException("Detalhe interno sensivel");

        ProblemDetail problem = handler.tratarErroInesperado(ex);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.value(), problem.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:interno"), problem.getType());
        assertFalse(problem.getDetail().contains("Detalhe interno sensivel"));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 404 Not Found para OrganizacaoNaoEncontradaException")
    void deveTratarOrganizacaoNaoEncontrada() {
        var ex = new OrganizacaoNaoEncontradaException("Organizacao nao encontrada.");

        ProblemDetail problem = handler.handleOrganizacaoNaoEncontrada(ex);

        assertEquals(HttpStatus.NOT_FOUND.value(), problem.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:organizacao-nao-encontrada"), problem.getType());
        assertEquals("Organizacao nao encontrada", problem.getTitle());
        assertEquals("Organizacao nao encontrada.", problem.getDetail());
        assertNotNull(problem.getProperties().get("timestamp"));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 403 Forbidden para PermissaoOrganizacaoNegadaException e AlvoPunidoException")
    void deveTratarAcessoNegadoOuPunido() {
        var exPermissao = new PermissaoOrganizacaoNegadaException("Sem permissao.");
        ProblemDetail problemPermissao = handler.handleAcessoNegadoOuPunido(exPermissao);

        assertEquals(HttpStatus.FORBIDDEN.value(), problemPermissao.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:acesso-negado"), problemPermissao.getType());
        assertEquals("Acesso negado", problemPermissao.getTitle());
        assertEquals("Sem permissao.", problemPermissao.getDetail());

        var exPunido = new AlvoPunidoException("Alvo punido.");
        ProblemDetail problemPunido = handler.handleAcessoNegadoOuPunido(exPunido);

        assertEquals(HttpStatus.FORBIDDEN.value(), problemPunido.getStatus());
        assertEquals("Alvo punido.", problemPunido.getDetail());
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 422 Unprocessable Entity para OperacaoOrganizacaoInvalidaException e PunicaoInvalidaException")
    void deveTratarOperacaoInvalida() {
        var exOrg = new OperacaoOrganizacaoInvalidaException("Operacao invalida.");
        ProblemDetail problemOrg = handler.handleOperacaoInvalida(exOrg);

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY.value(), problemOrg.getStatus());
        assertEquals(URI.create("urn:scheduler:erro:operacao-invalida"), problemOrg.getType());
        assertEquals("Operacao invalida", problemOrg.getTitle());
        assertEquals("Operacao invalida.", problemOrg.getDetail());

        var exPunicao = new PunicaoInvalidaException("Punicao invalida.");
        ProblemDetail problemPunicao = handler.handleOperacaoInvalida(exPunicao);

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY.value(), problemPunicao.getStatus());
        assertEquals("Punicao invalida.", problemPunicao.getDetail());
    }

    @SuppressWarnings("unused")
    private void metodoDummy(String param) {
    }
}