package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.usuario.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/convites")
@RequiredArgsConstructor
public class ConviteController {

    private final OrganizacaoService organizacaoService;

    @PostMapping("/{conviteId}/aceitar")
    public ResponseEntity<Void> aceitar(
            @PathVariable UUID conviteId,
            @AuthenticationPrincipal Usuario usuario) {
        organizacaoService.aceitarConvite(conviteId, usuario);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{conviteId}/recusar")
    public ResponseEntity<Void> recusar(
            @PathVariable UUID conviteId,
            @AuthenticationPrincipal Usuario usuario) {
        organizacaoService.recusarConvite(conviteId, usuario);
        return ResponseEntity.noContent().build();
    }
}