package io.github.viniciusocker.scheduler.punicao;

import lombok.Getter;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Getter
public enum RestricaoFuncional {
    // Restricoes de Usuario
    CRIAR_ORGANIZACAO(Set.of(TipoAlvoPunicao.USUARIO)),
    ACEITAR_CONVITES(Set.of(TipoAlvoPunicao.USUARIO)),

    // Restricoes de Organizacao
    ENVIAR_CONVITES(Set.of(TipoAlvoPunicao.ORGANIZACAO)),
    EDITAR_DADOS_ORGANIZACAO(Set.of(TipoAlvoPunicao.ORGANIZACAO)),
    CRIAR_NOVOS_AGENDAMENTOS(Set.of(TipoAlvoPunicao.ORGANIZACAO));

    private final Set<TipoAlvoPunicao> alvosPermitidos;

    RestricaoFuncional(Set<TipoAlvoPunicao> alvosPermitidos) {
        this.alvosPermitidos = alvosPermitidos;
    }

    /**
     * Metodo utilitario de catalogo: recebe a restricao e o alvo e retorna true/false se e valido.
     */
    public static boolean ehValidaPara(RestricaoFuncional restricao, TipoAlvoPunicao alvo) {
        return restricao != null && restricao.validaPara(alvo);
    }

    /**
     * Lista todas as restricoes validas para um determinado tipo de alvo.
     */
    public static List<RestricaoFuncional> listarPorAlvo(TipoAlvoPunicao alvo) {
        return Arrays.stream(values())
                .filter(restricao -> restricao.validaPara(alvo))
                .toList();
    }

    public boolean validaPara(TipoAlvoPunicao alvo) {
        return alvo != null && alvosPermitidos.contains(alvo);
    }

    /**
     * Rotulo legivel em pt-BR para exibicao em notificacoes e demais mensagens
     * ao usuario (helper centralizado de rotulos — nunca expor o ENUM cru).
     */
    public String rotulo() {
        return switch (this) {
            case CRIAR_ORGANIZACAO -> "Criar organizações";
            case ACEITAR_CONVITES -> "Aceitar convites";
            case ENVIAR_CONVITES -> "Enviar convites";
            case EDITAR_DADOS_ORGANIZACAO -> "Editar dados da organização";
            case CRIAR_NOVOS_AGENDAMENTOS -> "Criar novos agendamentos";
        };
    }
}