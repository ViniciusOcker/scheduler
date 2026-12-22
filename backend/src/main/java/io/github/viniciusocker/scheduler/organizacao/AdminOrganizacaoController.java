package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos.OrganizacaoResponse;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/admin/organizacoes")
@RequiredArgsConstructor
public class AdminOrganizacaoController {

    private final OrganizacaoService organizacaoService;

    @GetMapping
    public ResponseEntity<List<OrganizacaoResponse>> listarTodas(@AuthenticationPrincipal Usuario admin) {
        List<OrganizacaoResponse> todas = organizacaoService.listarTodasComoAdmin(admin).stream()
                .map(OrganizacaoResponse::de)
                .toList();
        return ResponseEntity.ok(todas);
    }

    @PostMapping("/{organizacaoId}/restaurar")
    public ResponseEntity<OrganizacaoResponse> restaurar(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario admin) {
        Organizacao restaurada = organizacaoService.restaurarComoAdmin(organizacaoId, admin);
        return ResponseEntity.ok(OrganizacaoResponse.de(restaurada));
    }
}