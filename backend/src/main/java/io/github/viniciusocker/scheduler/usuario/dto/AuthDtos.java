package io.github.viniciusocker.scheduler.usuario.dto;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegistrarUsuarioRequest(
            @NotBlank(message = "Nome é obrigatorio")
            @Size(max = 100, message = "Nome deve ter no maximo 100 caracteres")
            String nome,

            @NotBlank(message = "Sobrenome é obrigatorio")
            @Size(max = 150, message = "Sobrenome deve ter no maximo 150 caracteres")
            String sobrenome,

            @NotBlank(message = "E-mail é obrigatorio")
            @Email(message = "E-mail invalido")
            @Size(max = 255, message = "E-mail deve ter no maximo 255 caracteres")
            String email,

            @NotBlank(message = "Senha é obrigatoria")
            @Size(min = 8, max = 100, message = "Senha deve ter entre 8 e 100 caracteres")
            String senha
    ) {}

    public record LoginRequest(
            @NotBlank(message = "E-mail é obrigatorio")
            @Email(message = "E-mail invalido")
            String email,

            @NotBlank(message = "Senha é obrigatoria")
            String senha
    ) {}

    public record TokenResponse(
            String token,
            String tipo,
            long expiraEmSegundos
    ) {
        public TokenResponse(String token, long expiraEmSegundos) {
            this(token, "Bearer", expiraEmSegundos);
        }
    }

    public record PerfilUsuarioResponse(
            UUID id,
            String nome,
            String sobrenome,
            String email,
            StatusUsuario status,
            Set<PapelGlobal> papeisGlobais,
            Instant criadoEm,
            Instant alteradoEm
    ) {
        public static PerfilUsuarioResponse de(Usuario usuario) {
            return new PerfilUsuarioResponse(
                    usuario.getId(),
                    usuario.getNome(),
                    usuario.getSobrenome(),
                    usuario.getEmail(),
                    usuario.getStatus(),
                    usuario.getPapeisGlobais(),
                    usuario.getCriadoEm(),
                    usuario.getAlteradoEm()
            );
        }
    }

    /**
     * Autoedicao do proprio perfil (PATCH /usuarios/me): apenas nome/sobrenome.
     * E-mail e senha nao podem ser alterados por este endpoint (e-mail e a
     * identidade do usuario; senha passa por fluxo proprio).
     */
    public record AtualizarMeuPerfilRequest(
            @NotBlank(message = "Nome é obrigatorio")
            @Size(max = 100, message = "Nome deve ter no maximo 100 caracteres")
            String nome,

            @NotBlank(message = "Sobrenome é obrigatorio")
            @Size(max = 150, message = "Sobrenome deve ter no maximo 150 caracteres")
            String sobrenome
    ) {
    }

    public record UsuarioResumoResponse(
            UUID id,
            String nome,
            String sobrenome,
            String email
    ) {
        public static UsuarioResumoResponse de(Usuario usuario) {
            return new UsuarioResumoResponse(
                    usuario.getId(),
                    usuario.getNome(),
                    usuario.getSobrenome(),
                    usuario.getEmail()
            );
        }
    }
}