package io.github.viniciusocker.scheduler.organizacao;

public enum PapelOrganizacao {
    GERENCIA,
    SECRETARIA,
    ATENDENTE;

    /**
     * Rotulo legivel em pt-BR para exibicao em notificacoes e demais mensagens
     * ao usuario (helper centralizado de rotulos — nunca expor o ENUM cru).
     */
    public String rotulo() {
        return switch (this) {
            case GERENCIA -> "Gerência";
            case SECRETARIA -> "Secretaria";
            case ATENDENTE -> "Atendente";
        };
    }
}