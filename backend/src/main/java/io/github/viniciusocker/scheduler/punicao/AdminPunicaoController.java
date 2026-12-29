package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.AplicarPunicaoRequest;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.PerdoarPunicaoRequest;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.PunicaoResponse;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.RevogarPunicaoRequest;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Endpoints administrativos de punicao. A autorizacao por papel global
 * (SYSADMIN/OPERADOR para escrita e leitura) e responsabilidade exclusiva do
 * {@code SecurityConfig}, que protege tudo sob {@code /admin/punicoes/**}.
 */
@RestController
@RequestMapping("/admin/punicoes")
@RequiredArgsConstructor
public class AdminPunicaoController {

    private final PunicaoService punicaoService;

    @PostMapping
    public ResponseEntity<PunicaoResponse> aplicar(
            @AuthenticationPrincipal Usuario admin,
            @Valid @RequestBody AplicarPunicaoRequest request) {
        Punicao salva = punicaoService.aplicar(
                request.tipoAlvo(),
                request.alvoId(),
                request.tipo(),
                request.restricao(),
                request.motivo(),
                admin.getId(),
                request.expiraEm()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(PunicaoResponse.de(salva));
    }

    @PostMapping("/{punicaoId}/revogar")
    public ResponseEntity<PunicaoResponse> revogar(
            @PathVariable UUID punicaoId,
            @AuthenticationPrincipal Usuario admin,
            @Valid @RequestBody RevogarPunicaoRequest request) {
        Punicao revogada = punicaoService.revogar(punicaoId, admin.getId(), request.motivoRevogacao());
        return ResponseEntity.ok(PunicaoResponse.de(revogada));
    }

    /**
     * Perdao: encerra o efeito ativo sem apagar a punicao como erro (continua como
     * strike). Protegido pelo {@code SecurityConfig} em {@code /admin/punicoes/**}
     * (SYSADMIN/OPERADOR); advertencias e punicoes inativas sao rejeitadas como regra
     * de negocio (422).
     */
    @PostMapping("/{punicaoId}/perdoar")
    public ResponseEntity<PunicaoResponse> perdoar(
            @PathVariable UUID punicaoId,
            @AuthenticationPrincipal Usuario admin,
            @Valid @RequestBody PerdoarPunicaoRequest request) {
        Punicao perdoada = punicaoService.perdoar(punicaoId, admin.getId(), request.motivoPerdao());
        return ResponseEntity.ok(PunicaoResponse.de(perdoada));
    }

    @GetMapping
    public ResponseEntity<List<PunicaoResponse>> listarHistorico(
            @RequestParam TipoAlvoPunicao tipoAlvo,
            @RequestParam UUID alvoId) {
        List<PunicaoResponse> historico = punicaoService.listarHistorico(tipoAlvo, alvoId).stream()
                .map(PunicaoResponse::de)
                .toList();
        return ResponseEntity.ok(historico);
    }
}
