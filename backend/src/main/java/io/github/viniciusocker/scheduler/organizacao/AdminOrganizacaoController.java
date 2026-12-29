package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos;
import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos.OrganizacaoResponse;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) StatusOrganizacao status,
            @PageableDefault(size = 20, sort = "nome") Pageable pageable) {
        Page<OrganizacaoResponse> pagina = organizacaoService
                .listarTodasComoAdmin(nome, status, pageable)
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

    /**
     * Renomeacao pela administracao global (SYSADMIN/OPERADOR no SecurityConfig;
     * AUDITOR fica de fora deste matcher especifico). Nao ha endpoint de exclusao
     * de organizacoes (IAM embutido temporario — ver docs).
     */
    @PatchMapping("/{organizacaoId}")
    public ResponseEntity<OrganizacaoResponse> renomear(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario admin,
            @Valid @RequestBody RenomearOrganizacaoAdminRequest request) {
        Organizacao renomeada = organizacaoService.renomearComoAdmin(organizacaoId, request.nome(), admin);
        return ResponseEntity.ok(OrganizacaoResponse.de(renomeada));
    }

    public record RenomearOrganizacaoAdminRequest(
            @NotBlank(message = "Nome é obrigatorio")
            @Size(min = 2, max = 150, message = "Nome deve ter entre 2 e 150 caracteres")
            String nome
    ) {
    }
}