package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint de saude da plataforma. O acesso exclusivo a SYSADMIN e garantido
 * pelo {@code SecurityConfig} em {@code /admin/sistema/**}.
 */
@RestController
@RequestMapping("/admin/sistema")
@RequiredArgsConstructor
public class AdminSistemaController {

    private final CheckSystemService checkSystemService;

    @GetMapping("/check")
    public ResponseEntity<CheckSystemResponse> checkSystem() {
        return ResponseEntity.ok(checkSystemService.verificar());
    }
}
