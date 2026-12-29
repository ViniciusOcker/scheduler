package io.github.viniciusocker.scheduler.notificacao.dto;

import io.github.viniciusocker.scheduler.notificacao.Notificacao;
import io.github.viniciusocker.scheduler.notificacao.TipoNotificacao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NotificacaoDtos {

    private NotificacaoDtos() {
    }

    public record NotificacaoResponse(
            UUID id,
            TipoNotificacao tipo,
            String titulo,
            String mensagem,
            UUID referenciaId,
            boolean lida,
            Instant lidaEm,
            Instant criadoEm
    ) {
        public static NotificacaoResponse de(Notificacao n) {
            return new NotificacaoResponse(
                    n.getId(),
                    n.getTipo(),
                    n.getTitulo(),
                    n.getMensagem(),
                    n.getReferenciaId(),
                    n.isLida(),
                    n.getLidaEm(),
                    n.getCriadoEm()
            );
        }
    }

    /** Lista de notificacoes do usuario autenticado + contagem de nao lidas (sino). */
    public record MinhasNotificacoesResponse(
            long naoLidas,
            List<NotificacaoResponse> notificacoes
    ) {
    }
}