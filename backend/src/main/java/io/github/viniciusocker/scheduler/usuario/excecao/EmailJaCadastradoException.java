package io.github.viniciusocker.scheduler.usuario.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class EmailJaCadastradoException extends NegocioException {

    public EmailJaCadastradoException(String email) {
        super("Ja existe um usuario cadastrado com o e-mail: " + email);
    }
}