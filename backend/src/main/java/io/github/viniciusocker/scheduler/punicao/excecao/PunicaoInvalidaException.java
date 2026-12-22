package io.github.viniciusocker.scheduler.punicao.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class PunicaoInvalidaException extends NegocioException {

    public PunicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}