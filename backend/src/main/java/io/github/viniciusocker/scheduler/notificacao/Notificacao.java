package io.github.viniciusocker.scheduler.notificacao;

import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Notificacao generica endereçada a um usuario. Emissores tipicos: punicoes e perdooes
 * (diretas ao usuario ou ao dono/gerencia da organizacao punida) e, futuramente,
 * convites recebidos e avisos do sistema.
 */
@Entity
@Table(name = "notificacoes", indexes = {
        @Index(name = "idx_notificacao_usuario", columnList = "usuario_id, criado_em")
})
@Getter
@EqualsAndHashCode(of = "id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoNotificacao tipo;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(nullable = false, length = 1000)
    private String mensagem;

    @Column(name = "referencia_id")
    private UUID referenciaId;

    @Builder.Default
    @Column(nullable = false)
    private boolean lida = false;

    @Column(name = "lida_em")
    private Instant lidaEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @PrePersist
    void aoCriar() {
        this.criadoEm = Instant.now();
        if (this.lidaEm != null) {
            this.lida = true;
        }
    }

    /** Marca como lida de forma idempotente (registra {@code lidaEm} apenas na primeira vez). */
    public void marcarComoLida() {
        if (!this.lida) {
            this.lida = true;
            this.lidaEm = Instant.now();
        }
    }
}