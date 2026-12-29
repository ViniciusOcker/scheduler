package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.usuario.dto.AdminUsuarioDtos.AtualizarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AdminUsuarioDtos.CriarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AdminUsuarioDtos.GerenciarPapeisRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * IAM administrativo embutido para usuarios (temporario, ate a substituicao por
 * um servico de autenticacao dedicado — ver docs/README). A autorizacao por papel
 * global e exclusivamente do {@code SecurityConfig}:
 *
 * <ul>
 *   <li>{@code GET /admin/usuarios} — SYSADMIN, OPERADOR ou AUDITOR;</li>
 *   <li>{@code POST /admin/usuarios} — SYSADMIN ou OPERADOR;</li>
 *   <li>{@code PATCH /admin/usuarios/{id}} — SYSADMIN ou OPERADOR;</li>
 *   <li>{@code PATCH /admin/usuarios/{id}/papeis} — somente SYSADMIN.</li>
 * </ul>
 *
 * Nao existe endpoint de exclusao de usuarios (IAM minimo por decisao de escopo).
 */
@RestController
@RequestMapping("/admin/usuarios")
@RequiredArgsConstructor
public class AdminUsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping
    public ResponseEntity<Page<PerfilUsuarioResponse>> listarTodos(
            @RequestParam(required = false) String termo,
            @RequestParam(required = false) StatusUsuario status,
            @RequestParam(required = false) PapelGlobal papel,
            @PageableDefault(size = 20, sort = "nome") Pageable pageable) {
        return ResponseEntity.ok(usuarioService.listarComoAdmin(termo, status, papel, pageable));
    }

    @PostMapping
    public ResponseEntity<PerfilUsuarioResponse> criar(@Valid @RequestBody CriarUsuarioRequest request) {
        PerfilUsuarioResponse criado = usuarioService.criarComoAdmin(request);
        URI location = URI.create("/admin/usuarios/" + criado.id());
        return ResponseEntity.created(location).body(criado);
    }

    @PatchMapping("/{usuarioId}")
    public ResponseEntity<PerfilUsuarioResponse> atualizar(
            @PathVariable UUID usuarioId,
            @Valid @RequestBody AtualizarUsuarioRequest request) {
        return ResponseEntity.ok(usuarioService.atualizarComoAdmin(usuarioId, request));
    }

    @PatchMapping("/{usuarioId}/papeis")
    public ResponseEntity<PerfilUsuarioResponse> gerenciarPapeis(
            @PathVariable UUID usuarioId,
            @Valid @RequestBody GerenciarPapeisRequest request) {
        return ResponseEntity.ok(usuarioService.gerenciarPapeisComoAdmin(usuarioId, request));
    }
}