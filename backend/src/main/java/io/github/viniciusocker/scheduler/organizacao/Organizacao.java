package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "organizacoes", indexes = {
        @Index(name = "idx_org_status_atividade", columnList = "status, ultima_atividade_em")
})
@Getter
@EqualsAndHashCode(of = "id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class Organizacao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String nome;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dono_id", nullable = false)
    private Usuario dono;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusOrganizacao status = StatusOrganizacao.ATIVA;

    @Column(name = "ultima_atividade_em", nullable = false)
    private Instant ultimaAtividadeEm;

    @Column(name = "excluida_em")
    private Instant excluidaEm;

    @Column(name = "exclusao_fisica_prevista_para")
    private Instant exclusaoFisicaPrevistaPara;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "alterado_em", nullable = false)
    private Instant alteradoEm;

    @PrePersist
    void aoCriar() {
        Instant agora = Instant.now();
        this.criadoEm = agora;
        this.alteradoEm = agora;
        this.ultimaAtividadeEm = agora;
        if (this.status == null) {
            this.status = StatusOrganizacao.ATIVA;
        }
    }

    @PreUpdate
    void aoAtualizar() {
        this.alteradoEm = Instant.now();
    }

    public boolean estaAtiva() {
        return this.status == StatusOrganizacao.ATIVA;
    }

    public boolean estaExcluida() {
        return this.status == StatusOrganizacao.EXCLUIDA;
    }

    public boolean ehDono(UUID usuarioId) {
        return usuarioId != null && this.dono != null && usuarioId.equals(this.dono.getId());
    }

    public void alterarNome(String novoNome) {
        this.nome = novoNome.trim();
        registrarAtividade();
    }

    public void transferirPosse(Usuario novoDono) {
        this.dono = novoDono;
        registrarAtividade();
    }

    public void registrarAtividade() {
        this.ultimaAtividadeEm = Instant.now();
    }

    public void excluirLogicamente(Instant referencia) {
        if (this.status == StatusOrganizacao.EXCLUIDA) {
            throw new IllegalStateException("Organizacao ja se encontra excluida.");
        }
        this.status = StatusOrganizacao.EXCLUIDA;
        this.excluidaEm = referencia;
        this.exclusaoFisicaPrevistaPara = referencia.plus(30, ChronoUnit.DAYS);
    }

    public void restaurar() {
        if (this.status != StatusOrganizacao.EXCLUIDA) {
            throw new IllegalStateException("Apenas organizacoes excluidas podem ser restauradas.");
        }
        this.status = StatusOrganizacao.ATIVA;
        this.excluidaEm = null;
        this.exclusaoFisicaPrevistaPara = null;
        this.ultimaAtividadeEm = Instant.now();
    }
}