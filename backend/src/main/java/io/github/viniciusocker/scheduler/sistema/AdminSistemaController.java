package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.organizacao.excecao.PermissaoOrganizacaoNegadaException;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/sistema")
@RequiredArgsConstructor
public class AdminSistemaController {

    private final CheckSystemService checkSystemService;

    @GetMapping("/check")
    public ResponseEntity<CheckSystemResponse> checkSystem(@AuthenticationPrincipal Usuario usuario) {
        if (usuario == null || !usuario.isSysAdmin()) {
            throw new PermissaoOrganizacaoNegadaException("Acesso restrito a SYSADMIN.");
        }
        return ResponseEntity.ok(checkSystemService.verificar());
    }
}