package io.github.viniciusocker.scheduler.organizacao.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class PermissaoOrganizacaoNegadaException extends NegocioException {
    public PermissaoOrganizacaoNegadaException(String mensagem) {
        super(mensagem);
    }
}