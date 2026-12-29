package io.github.viniciusocker.scheduler.notificacao;

/**
 * Tipos de notificacao do sistema generico de avisos do usuario.
 *
 * <p>Os tipos de punicao espelham o efeito sobre o destinatario:
 * {@code ADVERTENCIA}, {@code PUNICAO_LIMITACAO} e {@code PUNICAO_BLOQUEIO} para
 * punicoes aplicadas a usuarios; {@code PUNICAO_ORGANIZACAO} para punicoes aplicadas
 * a organizacoes (notificam dono e gerencia); {@code PUNICAO_PERDOADA} quando uma
 * punicao ativa e perdoada. {@code CONVITE_RECEBIDO} e {@code SISTEMA} ficam reservados
 * para futuros emissores (convites e avisos administrativos).</p>
 */
public enum TipoNotificacao {
    ADVERTENCIA,
    PUNICAO_LIMITACAO,
    PUNICAO_BLOQUEIO,
    PUNICAO_PERDOADA,
    PUNICAO_ORGANIZACAO,
    CONVITE_RECEBIDO,
    SISTEMA
}