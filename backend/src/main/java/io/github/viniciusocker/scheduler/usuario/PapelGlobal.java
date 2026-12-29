package io.github.viniciusocker.scheduler.usuario;

public enum PapelGlobal {
    /**
     * Usuario padrao do sistema (cliente final, membro ou dono de organizacoes).
     */
    USUARIO,

    /**
     * Operador de suporte/moderacao: pode consultar organizacoes/usuarios,
     * aplicar advertencias/limitacoes e restaurar organizacoes excluidas.
     */
    OPERADOR,

    /**
     * Auditor interno: acesso somente leitura a historicos, auditorias e
     * status de punicoes/organizacoes para compliance e investigacao.
     */
    AUDITOR,

    /**
     * Administrador de sistema (root global): acesso irrestrito a operacoes
     * administrativas, punicoes permanentes, gestao de roles e checksystem.
     */
    SYSADMIN;

    public String getAuthority() {
        return "ROLE_" + this.name();
    }
}