package io.github.viniciusocker.scheduler.punicao.dto;

import io.github.viniciusocker.scheduler.punicao.Punicao;
import io.github.viniciusocker.scheduler.punicao.RestricaoFuncional;
import io.github.viniciusocker.scheduler.punicao.StatusPunicao;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.TipoPunicao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class PunicaoDtos {

    private PunicaoDtos() {
    }

    public record AplicarPunicaoRequest(
            @NotNull(message = "Tipo de alvo e obrigatorio")
            TipoAlvoPunicao tipoAlvo,

            @NotNull(message = "ID do alvo e obrigatorio")
            UUID alvoId,

            @NotNull(message = "Tipo de punicao e obrigatorio")
            TipoPunicao tipo,

            RestricaoFuncional restricao,

            @NotBlank(message = "Motivo e obrigatorio")
            @Size(max = 500, message = "Motivo deve ter no maximo 500 caracteres")
            String motivo,

            Instant expiraEm
    ) {
    }

    public record RevogarPunicaoRequest(
            @NotBlank(message = "Motivo da revogacao e obrigatorio")
            @Size(max = 500, message = "Motivo deve ter no maximo 500 caracteres")
            String motivoRevogacao
    ) {
    }

    public record PerdoarPunicaoRequest(
            @NotBlank(message = "Motivo do perdao e obrigatorio")
            @Size(max = 500, message = "Motivo deve ter no maximo 500 caracteres")
            String motivoPerdao
    ) {
    }

    public record PunicaoResponse(
            UUID id,
            TipoAlvoPunicao tipoAlvo,
            UUID alvoId,
            TipoPunicao tipo,
            RestricaoFuncional restricao,
            String motivo,
            UUID aplicadoPorId,
            Instant expiraEm,
            boolean ativa,
            StatusPunicao status,
            Instant revogadaEm,
            UUID revogadaPorId,
            String motivoRevogacao,
            Instant perdoadaEm,
            UUID perdoadaPorId,
            String motivoPerdao,
            Instant criadoEm
    ) {
        public static PunicaoResponse de(Punicao p) {
            return new PunicaoResponse(
                    p.getId(),
                    p.getTipoAlvo(),
                    p.getAlvoId(),
                    p.getTipo(),
                    p.getRestricao(),
                    p.getMotivo(),
                    p.getAplicadoPorId(),
                    p.getExpiraEm(),
                    p.isAtiva(),
                    p.statusPunicao(),
                    p.getRevogadaEm(),
                    p.getRevogadaPorId(),
                    p.getMotivoRevogacao(),
                    p.getPerdoadaEm(),
                    p.getPerdoadaPorId(),
                    p.getMotivoPerdao(),
                    p.getCriadoEm()
            );
        }
    }

    /**
     * Historico de punicoes de um alvo (usuario ou organizacao) acompanhado da
     * contagem de strikes: punicoes LIMITACAO/BLOQUEIO_* nao revogadas (perdoadas
     * continuam contando; advertencias e revogadas nao contam).
     */
    public record HistoricoPunicoesResponse(
            long strikes,
            List<PunicaoResponse> punicoes
    ) {
        public static HistoricoPunicoesResponse de(long strikes, List<Punicao> punicoes) {
            return new HistoricoPunicoesResponse(
                    strikes,
                    punicoes.stream().map(PunicaoResponse::de).toList()
            );
        }
    }
}