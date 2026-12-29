package io.github.viniciusocker.scheduler.punicao;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "punicoes", indexes = {
        @Index(name = "idx_punicao_alvo", columnList = "tipo_alvo, alvo_id, ativa")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class Punicao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_alvo", nullable = false, length = 30)
    private TipoAlvoPunicao tipoAlvo;

    @Column(name = "alvo_id", nullable = false)
    private UUID alvoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoPunicao tipo;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private RestricaoFuncional restricao;

    @Column(nullable = false, length = 500)
    private String motivo;

    @Column(name = "aplicado_por_id", nullable = false)
    private UUID aplicadoPorId;

    @Column(name = "expira_em")
    private Instant expiraEm;

    @Builder.Default
    @Column(nullable = false)
    private boolean ativa = true;

    @Column(name = "revogada_em")
    private Instant revogadaEm;

    @Column(name = "revogada_por_id")
    private UUID revogadaPorId;

    @Column(name = "motivo_revogacao", length = 500)
    private String motivoRevogacao;

    @Column(name = "perdoada_em")
    private Instant perdoadaEm;

    @Column(name = "perdoada_por_id")
    private UUID perdoadaPorId;

    @Column(name = "motivo_perdao", length = 500)
    private String motivoPerdao;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @PrePersist
    void aoCriar() {
        this.criadoEm = Instant.now();
    }

    public boolean estaVigente(Instant referencia) {
        if (!ativa) {
            return false;
        }
        return expiraEm == null || referencia.isBefore(expiraEm);
    }

    /**
     * Revogacao invalida a punicao como se ela nao tivesse existido (ex.: aplicada
     * por engano). Advertencias nao possuem revogacao. A punicao revogada NAO conta
     * como strike.
     */
    public void revogar(UUID adminId, String motivoRevogacao) {
        if (this.tipo == TipoPunicao.ADVERTENCIA) {
            throw new IllegalStateException("Advertencias nao possuem revogacao.");
        }
        if (!this.ativa) {
            throw new IllegalStateException("A punicao ja se encontra inativa (revogada ou perdoada).");
        }
        this.ativa = false;
        this.revogadaEm = Instant.now();
        this.revogadaPorId = adminId;
        this.motivoRevogacao = motivoRevogacao;
    }

    /**
     * Perdao encerra o efeito ativo da punicao SEM apaga-la como erro: a punicao
     * permanece registrada e continua contando como strike. Advertencias nao possuem
     * perdao (nao ha efeito ativo a encerrar).
     */
    public void perdoar(UUID adminId, String motivoPerdao) {
        if (this.tipo == TipoPunicao.ADVERTENCIA) {
            throw new IllegalStateException("Advertencias nao possuem perdao.");
        }
        if (!this.ativa) {
            throw new IllegalStateException("A punicao ja se encontra inativa (revogada ou perdoada).");
        }
        this.ativa = false;
        this.perdoadaEm = Instant.now();
        this.perdoadaPorId = adminId;
        this.motivoPerdao = motivoPerdao;
    }

    public boolean estaRevogada() {
        return this.revogadaEm != null;
    }

    public boolean estaPerdoada() {
        return this.perdoadaEm != null;
    }

    /** Situacao atual da punicao para exibicao: ATIVA, PERDOADA ou REVOGADA. */
    public StatusPunicao statusPunicao() {
        if (estaRevogada()) {
            return StatusPunicao.REVOGADA;
        }
        if (estaPerdoada()) {
            return StatusPunicao.PERDOADA;
        }
        return StatusPunicao.ATIVA;
    }

    /**
     * Regra de strike: contabiliza exclusivamente punições dos tipos
     * {@code LIMITACAO}, {@code BLOQUEIO_TEMPORARIO} ou {@code BLOQUEIO_PERMANENTE}
     * que NAO foram revogadas. Advertências e punições revogadas nao contam;
     * punições perdoadas continuam contando.
     */
    public boolean contaComoStrike() {
        boolean tipoContavel = this.tipo == TipoPunicao.LIMITACAO
                || this.tipo == TipoPunicao.BLOQUEIO_TEMPORARIO
                || this.tipo == TipoPunicao.BLOQUEIO_PERMANENTE;
        return tipoContavel && !estaRevogada();
    }
}