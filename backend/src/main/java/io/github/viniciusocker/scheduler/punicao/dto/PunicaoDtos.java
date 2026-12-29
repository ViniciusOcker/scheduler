package io.github.viniciusocker.scheduler.punicao.dto;

import io.github.viniciusocker.scheduler.punicao.Punicao;
import io.github.viniciusocker.scheduler.punicao.RestricaoFuncional;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.TipoPunicao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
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
            Instant revogadaEm,
            UUID revogadaPorId,
            String motivoRevogacao,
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
                    p.getRevogadaEm(),
                    p.getRevogadaPorId(),
                    p.getMotivoRevogacao(),
                    p.getCriadoEm()
            );
        }
    }
}