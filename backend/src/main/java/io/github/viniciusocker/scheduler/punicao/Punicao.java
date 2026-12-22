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

    public void revogar(UUID adminId, String motivoRevogacao) {
        if (!this.ativa) {
            throw new IllegalStateException("A punicao ja se encontra inativa ou revogada.");
        }
        this.ativa = false;
        this.revogadaEm = Instant.now();
        this.revogadaPorId = adminId;
        this.motivoRevogacao = motivoRevogacao;
    }
}