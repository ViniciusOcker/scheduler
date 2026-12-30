package io.github.viniciusocker.scheduler.punicao;

public enum TipoPunicao {
    ADVERTENCIA,
    LIMITACAO,
    BLOQUEIO_TEMPORARIO,
    BLOQUEIO_PERMANENTE;

    /**
     * Rotulo legivel em pt-BR para exibicao em notificacoes e demais mensagens
     * ao usuario (helper centralizado de rotulos — nunca expor o ENUM cru).
     */
    public String rotulo() {
        return switch (this) {
            case ADVERTENCIA -> "Advertência";
            case LIMITACAO -> "Limitação";
            case BLOQUEIO_TEMPORARIO -> "Bloqueio temporário";
            case BLOQUEIO_PERMANENTE -> "Bloqueio permanente";
        };
    }
}