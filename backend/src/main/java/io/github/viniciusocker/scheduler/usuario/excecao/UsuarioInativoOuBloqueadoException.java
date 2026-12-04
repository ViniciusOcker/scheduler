package io.github.viniciusocker.scheduler.usuario.excecao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;

public class UsuarioInativoOuBloqueadoException extends NegocioException {

    public UsuarioInativoOuBloqueadoException() {
        super("Conta de usuario inativa ou bloqueada");
    }
}