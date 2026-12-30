package io.github.viniciusocker.scheduler.notificacao;

/**
 * Tipos de notificacao do sistema generico de avisos do usuario.
 *
 * <p>Punicoes: {@code ADVERTENCIA}, {@code PUNICAO_LIMITACAO} e {@code PUNICAO_BLOQUEIO}
 * (punicoes a usuarios), {@code PUNICAO_ORGANIZACAO} (punicoes a organizacoes — dono,
 * gerencia e, em bloqueios, todos os membros), {@code PUNICAO_PERDOADA} e
 * {@code PUNICAO_REVOGADA} (perdao/revogacao).</p>
 *
 * <p>Organizacoes: {@code CONVITE_RECEBIDO}, {@code MEMBRO_REMOVIDO}, {@code PAPEL_ALTERADO},
 * {@code POSSE_TRANSFERIDA}, {@code ORGANIZACAO_RENOMEADA}, {@code ORGANIZACAO_EXCLUIDA} e
 * {@code ORGANIZACAO_RESTAURADA}. {@code SISTEMA} fica reservado a avisos administrativos
 * gerais. Titulos e mensagens sao sempre em pt-BR com acentuacao correta e sem expor
 * valores de ENUM crus.</p>
 */
public enum TipoNotificacao {
    ADVERTENCIA,
    PUNICAO_LIMITACAO,
    PUNICAO_BLOQUEIO,
    PUNICAO_PERDOADA,
    PUNICAO_REVOGADA,
    PUNICAO_ORGANIZACAO,
    CONVITE_RECEBIDO,
    MEMBRO_REMOVIDO,
    PAPEL_ALTERADO,
    POSSE_TRANSFERIDA,
    ORGANIZACAO_RENOMEADA,
    ORGANIZACAO_EXCLUIDA,
    ORGANIZACAO_RESTAURADA,
    SISTEMA
}