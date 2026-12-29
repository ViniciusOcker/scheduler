package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.organizacao.excecao.PermissaoOrganizacaoNegadaException;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.AplicarPunicaoRequest;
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

@RestController
@RequestMapping("/admin/punicoes")
@RequiredArgsConstructor
public class AdminPunicaoController {

    private final PunicaoService punicaoService;

    @PostMapping
    public ResponseEntity<PunicaoResponse> aplicar(
            @AuthenticationPrincipal Usuario admin,
            @Valid @RequestBody AplicarPunicaoRequest request) {
        exigirOperadorOuSuperior(admin);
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
        exigirOperadorOuSuperior(admin);
        Punicao revogada = punicaoService.revogar(punicaoId, admin.getId(), request.motivoRevogacao());
        return ResponseEntity.ok(PunicaoResponse.de(revogada));
    }

    @GetMapping
    public ResponseEntity<List<PunicaoResponse>> listarHistorico(
            @AuthenticationPrincipal Usuario admin,
            @RequestParam TipoAlvoPunicao tipoAlvo,
            @RequestParam UUID alvoId) {
        exigirAuditoriaGlobal(admin);
        List<PunicaoResponse> historico = punicaoService.listarHistorico(tipoAlvo, alvoId).stream()
                .map(PunicaoResponse::de)
                .toList();
        return ResponseEntity.ok(historico);
    }

    private void exigirOperadorOuSuperior(Usuario usuario) {
        if (usuario == null || !usuario.isOperadorOuSuperior()) {
            throw new PermissaoOrganizacaoNegadaException("Acesso restrito a SYSADMIN ou OPERADOR.");
        }
    }

    private void exigirAuditoriaGlobal(Usuario usuario) {
        if (usuario == null || !usuario.podeAuditarGlobalmente()) {
            throw new PermissaoOrganizacaoNegadaException("Acesso restrito a administradores e auditores do sistema.");
        }
    }
}