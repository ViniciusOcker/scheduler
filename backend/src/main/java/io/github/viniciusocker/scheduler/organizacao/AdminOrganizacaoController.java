package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos;
import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos.OrganizacaoResponse;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
    public ResponseEntity<Page<OrganizacaoResponse>> listarTodas(
            @AuthenticationPrincipal Usuario admin,
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) StatusOrganizacao status,
            @PageableDefault(size = 20, sort = "nome") Pageable pageable) {
        Page<OrganizacaoResponse> pagina = organizacaoService
                .listarTodasComoAdmin(admin, nome, status, pageable)
                .map(OrganizacaoResponse::de);
        return ResponseEntity.ok(pagina);
    }

    @PostMapping("/{organizacaoId}/restaurar")
    public ResponseEntity<OrganizacaoResponse> restaurar(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario admin) {
        Organizacao restaurada = organizacaoService.restaurarComoAdmin(organizacaoId, admin);
        return ResponseEntity.ok(OrganizacaoResponse.de(restaurada));
    }
}