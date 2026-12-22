package io.github.viniciusocker.scheduler.organizacao.evento;

import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.TipoAcaoAuditoria;

import java.util.UUID;

public record OrganizacaoEvento(
        Organizacao organizacao,
        UUID atorUsuarioId,
        String atorNomeEmail,
        TipoAcaoAuditoria acao,
        String detalhes
) {
}