package io.github.viniciusocker.scheduler.organizacao.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class OrganizacaoNaoEncontradaException extends NegocioException {
    public OrganizacaoNaoEncontradaException(String mensagem) {
        super(mensagem);
    }
}