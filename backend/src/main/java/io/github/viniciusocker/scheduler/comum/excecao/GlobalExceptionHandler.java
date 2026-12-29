package io.github.viniciusocker.scheduler.comum.excecao;

import io.github.viniciusocker.scheduler.organizacao.excecao.OperacaoOrganizacaoInvalidaException;
import io.github.viniciusocker.scheduler.organizacao.excecao.OrganizacaoNaoEncontradaException;
import io.github.viniciusocker.scheduler.notificacao.excecao.NotificacaoNaoEncontradaException;
import io.github.viniciusocker.scheduler.organizacao.excecao.PermissaoOrganizacaoNegadaException;
import io.github.viniciusocker.scheduler.punicao.excecao.AlvoPunidoException;
import io.github.viniciusocker.scheduler.punicao.excecao.PunicaoInvalidaException;
import io.github.viniciusocker.scheduler.usuario.excecao.CredenciaisInvalidasException;
import io.github.viniciusocker.scheduler.usuario.excecao.EmailJaCadastradoException;
import io.github.viniciusocker.scheduler.usuario.excecao.UsuarioInativoOuBloqueadoException;
import io.github.viniciusocker.scheduler.usuario.excecao.UsuarioNaoEncontradaException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EmailJaCadastradoException.class)
    public ProblemDetail tratarEmailJaCadastrado(EmailJaCadastradoException ex) {
        return criarProblemDetail(
                HttpStatus.CONFLICT,
                "urn:scheduler:erro:email-ja-cadastrado",
                "E-mail ja cadastrado",
                ex.getMessage()
        );
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ProblemDetail tratarCredenciaisInvalidas(CredenciaisInvalidasException ex) {
        return criarProblemDetail(
                HttpStatus.UNAUTHORIZED,
                "urn:scheduler:erro:credenciais-invalidas",
                "Credenciais invalidas",
                ex.getMessage()
        );
    }

    @ExceptionHandler(UsuarioInativoOuBloqueadoException.class)
    public ProblemDetail tratarUsuarioInativoOuBloqueado(UsuarioInativoOuBloqueadoException ex) {
        return criarProblemDetail(
                HttpStatus.FORBIDDEN,
                "urn:scheduler:erro:usuario-inativo-ou-bloqueado",
                "Acesso bloqueado",
                ex.getMessage()
        );
    }

    @ExceptionHandler(NegocioException.class)
    public ProblemDetail tratarNegocioGenerico(NegocioException ex) {
        return criarProblemDetail(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "urn:scheduler:erro:regra-negocio",
                "Violacao de regra de negocio",
                ex.getMessage()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail tratarValidacaoCampos(MethodArgumentNotValidException ex) {
        Map<String, String> erros = new LinkedHashMap<>();
        for (FieldError erro : ex.getBindingResult().getFieldErrors()) {
            erros.putIfAbsent(erro.getField(), erro.getDefaultMessage());
        }

        ProblemDetail problem = criarProblemDetail(
                HttpStatus.BAD_REQUEST,
                "urn:scheduler:erro:validacao",
                "Dados de entrada invalidos",
                "Um ou mais campos falharam na validacao."
        );
        problem.setProperty("erros", erros);
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail tratarJsonMalformado(HttpMessageNotReadableException ex) {
        return criarProblemDetail(
                HttpStatus.BAD_REQUEST,
                "urn:scheduler:erro:requisicao-invalida",
                "Corpo da requisicao invalido",
                "Nao foi possivel ler o JSON enviado na requisicao."
        );
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail tratarErroInesperado(Exception ex) {
        log.error("Erro inesperado nao tratado na requisicao", ex);
        return criarProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "urn:scheduler:erro:interno",
                "Erro interno do servidor",
                "Ocorreu um erro inesperado. Tente novamente mais tarde."
        );
    }

    @ExceptionHandler(OrganizacaoNaoEncontradaException.class)
    public ProblemDetail handleOrganizacaoNaoEncontrada(OrganizacaoNaoEncontradaException ex) {
        return criarProblemDetail(
                HttpStatus.NOT_FOUND,
                "urn:scheduler:erro:organizacao-nao-encontrada",
                "Organizacao nao encontrada",
                ex.getMessage()
        );
    }

    @ExceptionHandler({PermissaoOrganizacaoNegadaException.class, AlvoPunidoException.class})
    public ProblemDetail handleAcessoNegadoOuPunido(NegocioException ex) {
        return criarProblemDetail(
                HttpStatus.FORBIDDEN,
                "urn:scheduler:erro:acesso-negado",
                "Acesso negado",
                ex.getMessage()
        );
    }

    @ExceptionHandler(NotificacaoNaoEncontradaException.class)
    public ProblemDetail tratarNotificacaoNaoEncontrada(NotificacaoNaoEncontradaException ex) {
        return criarProblemDetail(
                HttpStatus.NOT_FOUND,
                "urn:scheduler:erro:notificacao-nao-encontrada",
                "Notificacao nao encontrada",
                ex.getMessage()
        );
    }

    @ExceptionHandler(UsuarioNaoEncontradaException.class)
    public ProblemDetail tratarUsuarioNaoEncontrado(UsuarioNaoEncontradaException ex) {
        return criarProblemDetail(
                HttpStatus.NOT_FOUND,
                "urn:scheduler:erro:usuario-nao-encontrado",
                "Usuario nao encontrado",
                ex.getMessage()
        );
    }

    @ExceptionHandler({OperacaoOrganizacaoInvalidaException.class, PunicaoInvalidaException.class})
    public ProblemDetail handleOperacaoInvalida(NegocioException ex) {
        return criarProblemDetail(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "urn:scheduler:erro:operacao-invalida",
                "Operacao invalida",
                ex.getMessage()
        );
    }

    private ProblemDetail criarProblemDetail(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(type));
        problem.setTitle(title);
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }
}