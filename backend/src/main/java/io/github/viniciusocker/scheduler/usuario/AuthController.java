package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UsuarioService usuarioService;

    @PostMapping("/registrar")
    public ResponseEntity<PerfilUsuarioResponse> registrar(@RequestBody @Valid RegistrarUsuarioRequest request) {
        PerfilUsuarioResponse perfil = usuarioService.registrar(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/usuarios/{id}")
                .buildAndExpand(perfil.id())
                .toUri();
        return ResponseEntity.created(location).body(perfil);
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@RequestBody @Valid LoginRequest request) {
        return ResponseEntity.ok(usuarioService.autenticar(request));
    }
}