package io.github.viniciusocker.scheduler.usuario;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "usuarios", indexes = {
        @Index(name = "idx_usuario_email", columnList = "email"),
        @Index(name = "idx_usuario_status_atividade", columnList = "status, ultima_atividade_em")
})
@Getter
@EqualsAndHashCode(of = "id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, length = 150)
    private String sobrenome;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 255)
    private String senhaHash;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusUsuario status = StatusUsuario.ATIVO;

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "usuario_papeis_globais",
            joinColumns = @JoinColumn(name = "usuario_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "papel", nullable = false, length = 30)
    private Set<PapelGlobal> papeisGlobais = new HashSet<>(Set.of(PapelGlobal.USUARIO));

    @Column(name = "ultimo_login_em")
    private Instant ultimoLoginEm;

    @Column(name = "ultima_atividade_em")
    private Instant ultimaAtividadeEm;

    @Column(name = "excluido_em")
    private Instant excluidoEm;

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
            this.status = StatusUsuario.ATIVO;
        }
        if (this.papeisGlobais == null || this.papeisGlobais.isEmpty()) {
            this.papeisGlobais = new HashSet<>(Set.of(PapelGlobal.USUARIO));
        }
    }

    @PreUpdate
    void aoAtualizar() {
        this.alteradoEm = Instant.now();
    }

    public boolean estaAtivo() {
        return this.status == StatusUsuario.ATIVO;
    }

    public boolean estaExcluido() {
        return this.status == StatusUsuario.EXCLUIDO;
    }

    public void registrarLogin() {
        Instant agora = Instant.now();
        this.ultimoLoginEm = agora;
        this.ultimaAtividadeEm = agora;
        if (this.status == StatusUsuario.INATIVO) {
            this.status = StatusUsuario.ATIVO;
        }
    }

    public void registrarAtividade() {
        this.ultimaAtividadeEm = Instant.now();
    }

    public void marcarComoInativo() {
        if (this.status == StatusUsuario.ATIVO) {
            this.status = StatusUsuario.INATIVO;
        }
    }

    public void excluirLogicamente(Instant referencia) {
        if (this.status == StatusUsuario.EXCLUIDO) {
            throw new IllegalStateException("Usuario ja se encontra excluido.");
        }
        this.status = StatusUsuario.EXCLUIDO;
        this.excluidoEm = referencia;
        this.exclusaoFisicaPrevistaPara = referencia.plus(30, ChronoUnit.DAYS);
    }

    public void restaurar() {
        if (this.status != StatusUsuario.EXCLUIDO) {
            throw new IllegalStateException("Apenas usuarios excluidos podem ser restaurados.");
        }
        this.status = StatusUsuario.ATIVO;
        this.excluidoEm = null;
        this.exclusaoFisicaPrevistaPara = null;
        this.ultimaAtividadeEm = Instant.now();
    }

    public boolean possuiPapel(PapelGlobal papel) {
        return this.papeisGlobais != null && this.papeisGlobais.contains(papel);
    }

    public boolean isSysAdmin() {
        return possuiPapel(PapelGlobal.SYSADMIN);
    }

    public boolean isOperadorOuSuperior() {
        return isSysAdmin() || possuiPapel(PapelGlobal.OPERADOR);
    }

    public boolean podeAuditarGlobalmente() {
        return isSysAdmin() || possuiPapel(PapelGlobal.OPERADOR) || possuiPapel(PapelGlobal.AUDITOR);
    }

    public void adicionarPapelGlobal(PapelGlobal papel) {
        if (this.papeisGlobais == null) {
            this.papeisGlobais = new HashSet<>();
        }
        this.papeisGlobais.add(papel);
    }

    /** Atualizacao de dados basicos de perfil (IAM administrativo temporario). */
    public void atualizarDadosBasicos(String nome, String sobrenome) {
        this.nome = nome;
        this.sobrenome = sobrenome;
    }

    /**
     * Substitui o conjunto de papeis globais. O papel base {@link PapelGlobal#USUARIO}
     * e sempre mantido (nao pode ser removido); os demais papéis sao substituidos
     * pelo conjunto informado. Usado pela administracao de papeis (IAM temporario).
     */
    public void substituirPapeisGlobais(java.util.Collection<PapelGlobal> papeis) {
        if (papeis == null || papeis.isEmpty()) {
            throw new IllegalStateException("Informe ao menos um papel global.");
        }
        Set<PapelGlobal> novos = new HashSet<>(papeis);
        novos.add(PapelGlobal.USUARIO);
        if (this.papeisGlobais == null) {
            this.papeisGlobais = new HashSet<>();
        }
        this.papeisGlobais.clear();
        this.papeisGlobais.addAll(novos);
    }

    public void removerPapelGlobal(PapelGlobal papel) {
        if (papel == PapelGlobal.USUARIO) {
            throw new IllegalArgumentException("O papel base USUARIO nao pode ser removido.");
        }
        if (this.papeisGlobais != null) {
            this.papeisGlobais.remove(papel);
        }
    }
}