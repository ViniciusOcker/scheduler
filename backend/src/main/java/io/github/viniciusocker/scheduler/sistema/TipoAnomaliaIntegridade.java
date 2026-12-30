package io.github.viniciusocker.scheduler.sistema;

/**
 * Tipos de anomalia detectados pela verificação leve de integridade de dados.
 * Cada tipo possui um rótulo pt-BR (nunca expor o ENUM cru na interface).
 */
public enum TipoAnomaliaIntegridade {

    USUARIO_SEM_PAPEL_BASE(
            "Usuário sem o papel base USUARIO",
            true
    ),
    EMAIL_DUPLICADO(
            "E-mail duplicado entre contas não excluídas",
            false
    ),
    USUARIO_EXCLUIDO_ATEM_POZO(
            "Usuário EXCLUIDO além do prazo de purga física (30 dias)",
            false
    ),
    ORGANIZACAO_EXCLUIDA_ATEM_POZO(
            "Organização EXCLUIDA além do prazo de purga física (30 dias)",
            false
    ),
    PUNICAO_EXPIRADA_ATIVA(
            "Punição com expiração vencida ainda marcada como ativa",
            false
    ),
    MEMBRO_ORFAO(
            "Membro de organização órfão (organização ou usuário inexistente)",
            true
    ),
    CONVITE_ORFAO(
            "Convite órfão (organização inexistente)",
            true
    ),
    AUDITORIA_ORFA(
            "Registro de auditoria órfão (organização inexistente)",
            false
    );

    private final String descricao;

    /**
     * {@code true} quando existe correção automática segura (o tipo aparece
     * nas correções do endpoint de integridade); {@code false} quando o tipo
     * é apenas informativo/reportável (a correção exige decisão de negócio ou
     * o job de ciclo de vida — ver {@code ManutencaoService}).
     */
    private final boolean corrigivelAutomaticamente;

    TipoAnomaliaIntegridade(String descricao, boolean corrigivelAutomaticamente) {
        this.descricao = descricao;
        this.corrigivelAutomaticamente = corrigivelAutomaticamente;
    }

    public String descricao() {
        return descricao;
    }

    public boolean corrigivelAutomaticamente() {
        return corrigivelAutomaticamente;
    }
}