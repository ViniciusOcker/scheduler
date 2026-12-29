package io.github.viniciusocker.scheduler.organizacao.dto;

import io.github.viniciusocker.scheduler.organizacao.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class OrganizacaoDtos {

    private OrganizacaoDtos() {
    }

    public record CriarOrganizacaoRequest(
            @NotBlank(message = "Nome da organizacao e obrigatorio")
            @Size(min = 2, max = 150, message = "Nome deve ter entre 2 e 150 caracteres")
            String nome
    ) {
    }

    public record AlterarNomeOrganizacaoRequest(
            @NotBlank(message = "Novo nome e obrigatorio")
            @Size(min = 2, max = 150, message = "Nome deve ter entre 2 e 150 caracteres")
            String nome
    ) {
    }

    public record EnviarConviteRequest(
            @NotBlank(message = "E-mail do convidado e obrigatorio")
            @Email(message = "E-mail invalido")
            String emailConvidado,

            @NotNull(message = "Papel do convite e obrigatorio")
            PapelOrganizacao papel
    ) {
    }

    public record TransferirPosseRequest(
            @NotNull(message = "ID do novo dono e obrigatorio")
            UUID novoDonoUsuarioId,

            @NotBlank(message = "Senha atual e obrigatoria")
            String senhaAtual
    ) {
    }

    public record ConfirmarSenhaRequest(
            @NotBlank(message = "Senha atual e obrigatoria")
            String senhaAtual
    ) {
    }

    public record OrganizacaoResponse(
            UUID id,
            String nome,
            UUID donoId,
            String donoEmail,
            StatusOrganizacao status,
            Instant ultimaAtividadeEm,
            Instant excluidaEm,
            Instant exclusaoFisicaPrevistaPara,
            Instant criadoEm,
            Instant alteradoEm
    ) {
        public static OrganizacaoResponse de(Organizacao org) {
            return new OrganizacaoResponse(
                    org.getId(),
                    org.getNome(),
                    org.getDono().getId(),
                    org.getDono().getEmail(),
                    org.getStatus(),
                    org.getUltimaAtividadeEm(),
                    org.getExcluidaEm(),
                    org.getExclusaoFisicaPrevistaPara(),
                    org.getCriadoEm(),
                    org.getAlteradoEm()
            );
        }
    }

    public record MinhaOrganizacaoResponse(
            UUID organizacaoId,
            String nome,
            PapelOrganizacao papel,
            boolean ehDono,
            StatusOrganizacao status
    ) {
        public static MinhaOrganizacaoResponse de(MembroOrganizacao membro, UUID usuarioId) {
            Organizacao org = membro.getOrganizacao();
            return new MinhaOrganizacaoResponse(
                    org.getId(),
                    org.getNome(),
                    membro.getPapel(),
                    org.ehDono(usuarioId),
                    org.getStatus()
            );
        }
    }

    public record ConviteResponse(
            UUID id,
            UUID organizacaoId,
            String organizacaoNome,
            String emailConvidado,
            PapelOrganizacao papel,
            StatusConvite status,
            Instant expiraEm,
            Instant criadoEm
    ) {
        public static ConviteResponse de(ConviteOrganizacao convite) {
            return new ConviteResponse(
                    convite.getId(),
                    convite.getOrganizacao().getId(),
                    convite.getOrganizacao().getNome(),
                    convite.getEmailConvidado(),
                    convite.getPapel(),
                    convite.getStatus(),
                    convite.getExpiraEm(),
                    convite.getCriadoEm()
            );
        }
    }

    public record AuditoriaResponse(
            UUID id,
            UUID atorUsuarioId,
            String atorNomeEmail,
            TipoAcaoAuditoria acao,
            String detalhes,
            Instant criadoEm
    ) {
        public static AuditoriaResponse de(AuditoriaOrganizacao audit) {
            return new AuditoriaResponse(
                    audit.getId(),
                    audit.getAtorUsuarioId(),
                    audit.getAtorNomeEmail(),
                    audit.getAcao(),
                    audit.getDetalhes(),
                    audit.getCriadoEm()
            );
        }
    }

    public record AlterarPapelMembroRequest(
            @NotNull(message = "Novo papel e obrigatorio")
            PapelOrganizacao papel
    ) {
    }

    public record OrganizacaoDetalheResponse(
            UUID id,
            String nome,
            UUID donoId,
            String donoEmail,
            StatusOrganizacao status,
            PapelOrganizacao meuPapel,
            boolean ehDono,
            Instant ultimaAtividadeEm,
            Instant criadoEm,
            Instant alteradoEm
    ) {
        public static OrganizacaoDetalheResponse de(Organizacao org, MembroOrganizacao membro, UUID usuarioId) {
            return new OrganizacaoDetalheResponse(
                    org.getId(),
                    org.getNome(),
                    org.getDono().getId(),
                    org.getDono().getEmail(),
                    org.getStatus(),
                    membro.getPapel(),
                    org.ehDono(usuarioId),
                    org.getUltimaAtividadeEm(),
                    org.getCriadoEm(),
                    org.getAlteradoEm()
            );
        }
    }

    public record MembroOrganizacaoResponse(
            UUID usuarioId,
            String nome,
            String sobrenome,
            String email,
            PapelOrganizacao papel,
            boolean ehDono
    ) {
        public static MembroOrganizacaoResponse de(MembroOrganizacao membro) {
            var u = membro.getUsuario();
            var org = membro.getOrganizacao();
            return new MembroOrganizacaoResponse(
                    u.getId(),
                    u.getNome(),
                    u.getSobrenome(),
                    u.getEmail(),
                    membro.getPapel(),
                    org.ehDono(u.getId())
            );
        }
    }
}