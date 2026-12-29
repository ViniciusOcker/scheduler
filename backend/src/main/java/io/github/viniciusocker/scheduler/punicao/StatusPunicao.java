package io.github.viniciusocker.scheduler.punicao;

/**
 * Situacao de uma punicao para exibicao:
 * <ul>
 *   <li>{@code ATIVA} — em vigor (dentro do prazo, quando temporaria);</li>
 *   <li>{@code PERDOADA} — efeito ativo encerrado por perdao, mantida como registro
 *       (e como strike);</li>
 *   <li>{@code REVOGADA} — invalidada (ex.: aplicada por engano); nao conta como strike.</li>
 * </ul>
 */
public enum StatusPunicao {
    ATIVA,
    PERDOADA,
    REVOGADA
}