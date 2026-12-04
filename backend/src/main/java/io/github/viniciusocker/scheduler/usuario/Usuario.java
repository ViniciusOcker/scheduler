package io.github.viniciusocker.scheduler.usuario;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "usuarios")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @EqualsAndHashCode.Include
    private UUID id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, length = 150)
    private String sobrenome;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "senha_hash", nullable = false)
    private String senhaHash;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusUsuario status = StatusUsuario.ATIVO;

    @Builder.Default
    @Column(nullable = false)
    private boolean admin = false;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "alterado_em", nullable = false)
    private Instant alteradoEm;

    @Column(name = "desativado_em")
    private Instant desativadoEm;

    @Column(name = "bloqueado_em")
    private Instant bloqueadoEm;

    public void desativar() {
        this.status = StatusUsuario.INATIVO;
        this.desativadoEm = Instant.now();
    }

    public void bloquear() {
        this.status = StatusUsuario.BLOQUEADO;
        this.bloqueadoEm = Instant.now();
    }

    public void ativar() {
        this.status = StatusUsuario.ATIVO;
        this.desativadoEm = null;
        this.bloqueadoEm = null;
    }

    public boolean estaAtivo() {
        return this.status == StatusUsuario.ATIVO;
    }
}