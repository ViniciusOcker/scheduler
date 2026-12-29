package io.github.viniciusocker.scheduler.usuario.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class UsuarioNaoEncontradaException extends NegocioException {

    public UsuarioNaoEncontradaException(String mensagem) {
        super(mensagem);
    }
}