package io.github.viniciusocker.scheduler.usuario.dto;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.LoginRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.RegistrarUsuarioRequest;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.TokenResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthDtosTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    @Test
    @DisplayName("Deve validar RegistrarUsuarioRequest quando todos os campos estao corretos")
    void deveValidarRegistrarUsuarioRequestValido() {
        var request = new RegistrarUsuarioRequest(
                "Vinicius",
                "Ocker Fagundes",
                "vinicius@exemplo.com",
                "SenhaForte123"
        );

        Set<ConstraintViolation<RegistrarUsuarioRequest>> violacoes = validator.validate(request);
        assertTrue(violacoes.isEmpty());
    }

    @Test
    @DisplayName("Deve falhar validacao de RegistrarUsuarioRequest quando campos obrigatorios estao vazios ou invalidos")
    void deveFalharRegistrarUsuarioRequestInvalido() {
        var request = new RegistrarUsuarioRequest(
                "",
                "   ",
                "email-invalido",
                "1234567" // menos de 8 caracteres
        );

        Set<ConstraintViolation<RegistrarUsuarioRequest>> violacoes = validator.validate(request);
        assertEquals(4, violacoes.size());
    }

    @Test
    @DisplayName("Deve falhar validacao quando nome ou sobrenome excedem o limite de caracteres")
    void deveFalharQuandoNomeOuSobrenomeExcedemLimite() {
        var request = new RegistrarUsuarioRequest(
                "a".repeat(101),
                "b".repeat(151),
                "valido@exemplo.com",
                "SenhaForte123"
        );

        Set<ConstraintViolation<RegistrarUsuarioRequest>> violacoes = validator.validate(request);
        assertEquals(2, violacoes.size());
    }

    @Test
    @DisplayName("Deve validar LoginRequest com email e senha preenchidos")
    void deveValidarLoginRequest() {
        var valido = new LoginRequest("vinicius@exemplo.com", "SenhaForte123");
        assertTrue(validator.validate(valido).isEmpty());

        var invalido = new LoginRequest("nao-e-email", "");
        assertEquals(2, validator.validate(invalido).size());
    }

    @Test
    @DisplayName("Deve preencher tipo Bearer por padrao no TokenResponse")
    void deveCriarTokenResponseComTipoBearer() {
        var response = new TokenResponse("jwt.token.aqui", 14400L);

        assertEquals("jwt.token.aqui", response.token());
        assertEquals("Bearer", response.tipo());
        assertEquals(14400L, response.expiraEmSegundos());
    }

    @Test
    @DisplayName("Deve mapear entidade Usuario para PerfilUsuarioResponse corretamente")
    void deveMapearUsuarioParaPerfilResponse() {
        UUID id = UUID.randomUUID();
        Instant agora = Instant.now();

        Usuario usuario = Usuario.builder()
                .id(id)
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("vinicius@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(Set.of(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN))
                .criadoEm(agora)
                .alteradoEm(agora)
                .build();

        PerfilUsuarioResponse response = PerfilUsuarioResponse.de(usuario);

        assertEquals(id, response.id());
        assertEquals("Vinicius", response.nome());
        assertEquals("Fagundes", response.sobrenome());
        assertEquals("vinicius@exemplo.com", response.email());
        assertEquals(StatusUsuario.ATIVO, response.status());
        assertTrue(response.papeisGlobais().contains(PapelGlobal.SYSADMIN));
        assertTrue(response.papeisGlobais().contains(PapelGlobal.USUARIO));
        assertEquals(agora, response.criadoEm());
        assertEquals(agora, response.alteradoEm());
    }
}