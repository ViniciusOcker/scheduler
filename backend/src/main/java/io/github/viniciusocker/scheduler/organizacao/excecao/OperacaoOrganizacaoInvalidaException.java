package io.github.viniciusocker.scheduler.organizacao.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class OperacaoOrganizacaoInvalidaException extends NegocioException {
    public OperacaoOrganizacaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}