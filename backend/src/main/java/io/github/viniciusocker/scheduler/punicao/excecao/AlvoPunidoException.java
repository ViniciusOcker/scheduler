package io.github.viniciusocker.scheduler.punicao.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class AlvoPunidoException extends NegocioException {

    public AlvoPunidoException(String mensagem) {
        super(mensagem);
    }
}