package io.github.viniciusocker.scheduler.notificacao.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class NotificacaoNaoEncontradaException extends NegocioException {

    public NotificacaoNaoEncontradaException(String mensagem) {
        super(mensagem);
    }
}