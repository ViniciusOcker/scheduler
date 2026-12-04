package io.github.viniciusocker.scheduler.comum.excecao;

public abstract class NegocioException extends RuntimeException {

    protected NegocioException(String message) {
        super(message);
    }
}