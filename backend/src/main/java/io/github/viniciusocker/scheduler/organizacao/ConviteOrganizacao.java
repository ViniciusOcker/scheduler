package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "convites_organizacao", indexes = {
        @Index(name = "idx_convite_email_status", columnList = "email_convidado, status")
})
@Getter
@EqualsAndHashCode(of = "id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class ConviteOrganizacao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizacao_id", nullable = false)
    private Organizacao organizacao;

    @Column(name = "email_convidado", nullable = false, length = 255)
    private String emailConvidado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PapelOrganizacao papel;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "convidado_por_id", nullable = false)
    private Usuario convidadoPor;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusConvite status = StatusConvite.PENDENTE;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "alterado_em", nullable = false)
    private Instant alteradoEm;

    @PrePersist
    void aoCriar() {
        Instant agora = Instant.now();
        this.criadoEm = agora;
        this.alteradoEm = agora;
        if (this.status == null) {
            this.status = StatusConvite.PENDENTE;
        }
    }

    @PreUpdate
    void aoAtualizar() {
        this.alteradoEm = Instant.now();
    }

    public boolean estaExpirado(Instant referencia) {
        return !referencia.isBefore(this.expiraEm);
    }

    public void aceitar() {
        this.status = StatusConvite.ACEITO;
    }

    public void recusar() {
        this.status = StatusConvite.RECUSADO;
    }

    public void cancelar() {
        this.status = StatusConvite.CANCELADO;
    }

    public void marcarComoExpirado() {
        this.status = StatusConvite.EXPIRADO;
    }
}