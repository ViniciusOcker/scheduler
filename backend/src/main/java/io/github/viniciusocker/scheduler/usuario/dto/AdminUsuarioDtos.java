package io.github.viniciusocker.scheduler.usuario.dto;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * DTOs do IAM administrativo embutido (temporario, ate a substituicao por um
 * servico de autenticao dedicado — ver ADR/docs). Nao ha endpoint de exclusao
 * de usuarios por decisao de escopo.
 */
public final class AdminUsuarioDtos {

    private AdminUsuarioDtos() {
    }

    /**
     * Criacao de usuario pela administracao global. Os papeis iniciais sao
     * opcionais: o papel base {@code USUARIO} e sempre incluido; papeis
     * administrativos informados sao concedidos na criacao.
     */
    public record CriarUsuarioRequest(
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
            String senha,

            @Size(max = 4, message = "Conjunto de papeis invalido")
            Set<PapelGlobal> papeis
    ) {
    }

    /** Atualizacao dos dados basicos de perfil (nome/sobrenome). */
    public record AtualizarUsuarioRequest(
            @NotBlank(message = "Nome é obrigatorio")
            @Size(max = 100, message = "Nome deve ter no maximo 100 caracteres")
            String nome,

            @NotBlank(message = "Sobrenome é obrigatorio")
            @Size(max = 150, message = "Sobrenome deve ter no maximo 150 caracteres")
            String sobrenome
    ) {
    }

    /**
     * Gestao de papeis globais: o conjunto informado SUBSTITUI os papeis
     * administrativos atuais; o papel base {@code USUARIO} e sempre mantido.
     * Acesso restrito a {@code SYSADMIN} no {@code SecurityConfig}.
     */
    public record GerenciarPapeisRequest(
            @NotEmpty(message = "Informe ao menos um papel global")
            Set<PapelGlobal> papeis
    ) {
    }
}