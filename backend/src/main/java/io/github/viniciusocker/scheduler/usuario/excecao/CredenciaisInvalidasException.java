package io.github.viniciusocker.scheduler.usuario.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class CredenciaisInvalidasException extends NegocioException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha invalidos");
    }
}