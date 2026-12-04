package io.github.viniciusocker.scheduler.usuario;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthEPerfilIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @BeforeEach
    void limparBanco() {
        usuarioRepository.deleteAll();
    }

    @Test
    @DisplayName("Fluxo completo: registrar usuario, autenticar e consultar perfil com token Bearer")
    void deveExecutarFluxoCompletoDeCadastroLoginEPerfil() throws Exception {
        String payloadRegistro = """
                {
                  "nome": "Sofia",
                  "sobrenome": "Fagundes",
                  "email": "sofia@exemplo.com",
                  "senha": "SenhaForte123"
                }
                """;

        // 1. Cadastro -> 201 Created com Location e dados do perfil
        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadRegistro))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.nome").value("Sofia"))
                .andExpect(jsonPath("$.sobrenome").value("Fagundes"))
                .andExpect(jsonPath("$.email").value("sofia@exemplo.com"))
                .andExpect(jsonPath("$.status").value("ATIVO"))
                .andExpect(jsonPath("$.admin").value(false))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        // 2. Login -> 200 OK com token JWT de 4 horas (14400s)
        String payloadLogin = """
                {
                  "email": "sofia@exemplo.com",
                  "senha": "SenhaForte123"
                }
                """;

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadLogin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEmSegundos").value(14400))
                .andReturn();

        String respostaJson = loginResult.getResponse().getContentAsString();
        String token = extrairCampoJson(respostaJson, "token");

        // 3. Consulta do proprio perfil -> 200 OK
        mockMvc.perform(get("/usuarios/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("sofia@exemplo.com"))
                .andExpect(jsonPath("$.nome").value("Sofia"));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 409 Conflict ao tentar cadastrar e-mail duplicado")
    void deveRetornarConflitoParaEmailDuplicado() throws Exception {
        String payload = """
                {
                  "nome": "Vinicius",
                  "sobrenome": "Ocker",
                  "email": "vinicius@exemplo.com",
                  "senha": "SenhaForte123"
                }
                """;

        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:email-ja-cadastrado"))
                .andExpect(jsonPath("$.title").value("E-mail ja cadastrado"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 400 Bad Request com mapa de erros quando campos forem invalidos")
    void deveRetornarBadRequestNaValidacaoDeCampos() throws Exception {
        String payloadInvalido = """
                {
                  "nome": "",
                  "sobrenome": "Ocker",
                  "email": "invalido",
                  "senha": "123"
                }
                """;

        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:validacao"))
                .andExpect(jsonPath("$.erros.nome").exists())
                .andExpect(jsonPath("$.erros.email").exists())
                .andExpect(jsonPath("$.erros.senha").exists());
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 401 Unauthorized para senha incorreta")
    void deveRetornarUnauthorizedParaSenhaIncorreta() throws Exception {
        String payloadRegistro = """
                {
                  "nome": "Sofia",
                  "sobrenome": "Fagundes",
                  "email": "sofia@exemplo.com",
                  "senha": "SenhaForte123"
                }
                """;

        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadRegistro))
                .andExpect(status().isCreated());

        String payloadLoginErrado = """
                {
                  "email": "sofia@exemplo.com",
                  "senha": "SenhaErrada999"
                }
                """;

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadLoginErrado))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:credenciais-invalidas"));
    }

    @Test
    @DisplayName("Deve bloquear acesso a /usuarios/me sem token, com token invalido ou quando usuario for bloqueado")
    void deveBloquearAcessoNaoAutenticadoOuUsuarioBloqueado() throws Exception {
        // Sem token
        mockMvc.perform(get("/usuarios/me"))
                .andExpect(status().isForbidden());

        // Token adulterado
        mockMvc.perform(get("/usuarios/me")
                        .header("Authorization", "Bearer token.invalido.aqui"))
                .andExpect(status().isForbidden());

        // Cadastra, faz login e bloqueia a conta no banco em seguida
        String payloadRegistro = """
                {
                  "nome": "Conta",
                  "sobrenome": "Bloqueada",
                  "email": "bloqueada@exemplo.com",
                  "senha": "SenhaForte123"
                }
                """;

        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadRegistro))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "bloqueada@exemplo.com", "senha": "SenhaForte123" }
                                """))
                .andReturn();

        String token = extrairCampoJson(loginResult.getResponse().getContentAsString(), "token");

        Usuario usuario = usuarioRepository.findByEmail("bloqueada@exemplo.com").orElseThrow();
        usuario.bloquear();
        usuarioRepository.save(usuario);

        // Token ainda esta no prazo, mas JwtAuthFilter barra imediatamente porque estaAtivo() == false
        mockMvc.perform(get("/usuarios/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        // Nova tentativa de login tambem deve retornar 403 ProblemDetail
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "bloqueada@exemplo.com", "senha": "SenhaForte123" }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:usuario-inativo-ou-bloqueado"));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 400 Bad Request quando o JSON enviado estiver malformado")
    void deveRetornarBadRequestParaJsonMalformado() throws Exception {
        String jsonQuebrado = "{ \"email\": \"sofia@exemplo.com\", ";

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonQuebrado))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:requisicao-invalida"))
                .andExpect(jsonPath("$.title").value("Corpo da requisicao invalido"));
    }

    private String extrairCampoJson(String json, String campo) {
        String chave = "\"" + campo + "\":\"";
        int inicio = json.indexOf(chave) + chave.length();
        int fim = json.indexOf("\"", inicio);
        return json.substring(inicio, fim);
    }
}