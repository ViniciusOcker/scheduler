package io.github.viniciusocker.scheduler.organizacao;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "auditoria_organizacao", indexes = {
        @Index(name = "idx_auditoria_org_data", columnList = "organizacao_id, criado_em")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class AuditoriaOrganizacao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizacao_id", nullable = false, updatable = false)
    private Organizacao organizacao;

    @Column(name = "ator_usuario_id", updatable = false)
    private UUID atorUsuarioId;

    @Column(name = "ator_nome_email", nullable = false, length = 300, updatable = false)
    private String atorNomeEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private TipoAcaoAuditoria acao;

    @Column(nullable = false, length = 1000, updatable = false)
    private String detalhes;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @PrePersist
    void aoCriar() {
        this.criadoEm = Instant.now();
    }

    @PreUpdate
    void impedirAtualizacao() {
        throw new UnsupportedOperationException("Registros de auditoria da ConviteOrganizacaoRepository sao imutaveis.");
    }
}