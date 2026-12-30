package io.github.viniciusocker.scheduler.comum.auditoria;

/**
 * Catálogo de {@code eventType} usados na auditoria via log (logs estruturados
 * JSON consumidos pelo Loki). Ações de organização reutilizam os nomes de
 * {@code TipoAcaoAuditoria} (ex.: {@code CONVITE_ENVIADO}) como eventType.
 */
public final class EventosAuditoria {

    // Acesso e autenticação
    public static final String LOGIN_SUCESSO = "LOGIN_SUCESSO";
    public static final String LOGIN_FALHOU = "LOGIN_FALHOU";
    public static final String REGISTRO_SUCESSO = "REGISTRO_SUCESSO";

    // Moderação/punições
    public static final String PUNICAO_APLICADA = "PUNICAO_APLICADA";
    public static final String PUNICAO_REVOGADA = "PUNICAO_REVOGADA";
    public static final String PUNICAO_PERDOADA = "PUNICAO_PERDOADA";

    // IAM administrativo
    public static final String IAM_USUARIO_CRIADO = "IAM_USUARIO_CRIADO";
    public static final String IAM_USUARIO_EDITADO = "IAM_USUARIO_EDITADO";
    public static final String IAM_PAPEIS_ALTERADOS = "IAM_PAPELS_ALTERADOS";

    // Ciclo de vida (agendado e manual)
    public static final String CICLO_VIDA_USUARIO_INATIVADO = "CICLO_VIDA_USUARIO_INATIVADO";
    public static final String CICLO_VIDA_USUARIO_PURGADO = "CICLO_VIDA_USUARIO_PURGADO";
    public static final String CICLO_VIDA_ORGANIZACAO_EXCLUIDA_LOGICAMENTE = "CICLO_VIDA_ORGANIZACAO_EXCLUIDA_LOGICAMENTE";
    public static final String CICLO_VIDA_ORGANIZACAO_PURGADA = "CICLO_VIDA_ORGANIZACAO_PURGADA";
    public static final String MANUTENCAO_CICLO_VIDA_USUARIOS = "MANUTENCAO_CICLO_VIDA_USUARIOS";
    public static final String MANUTENCAO_CICLO_VIDA_ORGANIZACOES = "MANUTENCAO_CICLO_VIDA_ORGANIZACOES";

    // Integridade de dados
    public static final String INTEGRIDADE_VERIFICADA = "INTEGRIDADE_VERIFICADA";
    public static final String INTEGRIDADE_CORRECOES_APLICADAS = "INTEGRIDADE_CORRECOES_APLICADAS";

    private EventosAuditoria() {
    }
}