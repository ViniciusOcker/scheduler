package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.notificacao.NotificacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.ConviteOrganizacaoRepository;
import io.github.viniciusocker.scheduler.punicao.Punicao;
import io.github.viniciusocker.scheduler.punicao.PunicaoRepository;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.TipoPunicao;
import io.github.viniciusocker.scheduler.punicao.RestricaoFuncional;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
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

import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthEPerfilIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditoriaOrganizacaoRepository auditoriaRepository;

    @Autowired
    private ConviteOrganizacaoRepository conviteRepository;

    @Autowired
    private MembroOrganizacaoRepository membroRepository;

    @Autowired
    private OrganizacaoRepository organizacaoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PunicaoRepository punicaoRepository;

    @Autowired
    private NotificacaoRepository notificacaoRepository;

    @Autowired
    private io.github.viniciusocker.scheduler.comum.seguranca.JwtService jwtService;

    @BeforeEach
    void limparBanco() {
        notificacaoRepository.deleteAll();
        punicaoRepository.deleteAll();
        auditoriaRepository.deleteAll();
        conviteRepository.deleteAll();
        membroRepository.deleteAll();
        organizacaoRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    @DisplayName("Fluxo completo: registrar usuario, autenticar e consultar perfil com token Bearer")
    void deveExecutarFluxoCompletoDeCadastroLoginEPerfil() throws Exception {
        String payloadRegistro = """
                {
                  "nome": "Vinicius",
                  "sobrenome": "Fagundes",
                  "email": "Vinicius@exemplo.com",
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
                .andExpect(jsonPath("$.nome").value("Vinicius"))
                .andExpect(jsonPath("$.sobrenome").value("Fagundes"))
                .andExpect(jsonPath("$.email").value("vinicius@exemplo.com"))
                .andExpect(jsonPath("$.status").value("ATIVO"))
                .andExpect(jsonPath("$.papeisGlobais").isArray())
                .andExpect(jsonPath("$.papeisGlobais[0]").value("USUARIO"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        // 2. Login -> 200 OK com token JWT de 4 horas (14400s)
        String payloadLogin = """
                {
                  "email": "vinicius@exemplo.com",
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
                .andExpect(jsonPath("$.email").value("vinicius@exemplo.com"))
                .andExpect(jsonPath("$.nome").value("Vinicius"));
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
                  "nome": "Vinicius",
                  "sobrenome": "Fagundes",
                  "email": "Vinicius@exemplo.com",
                  "senha": "SenhaForte123"
                }
                """;

        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadRegistro))
                .andExpect(status().isCreated());

        String payloadLoginErrado = """
                {
                  "email": "Vinicius@exemplo.com",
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
    @DisplayName("Deve bloquear acesso a /usuarios/me sem token, com token invalido ou quando usuario for excluido logicamente")
    void deveBloquearAcessoNaoAutenticadoOuUsuarioExcluido() throws Exception {
        // Sem token
        mockMvc.perform(get("/usuarios/me"))
                .andExpect(status().isForbidden());

        // Token adulterado
        mockMvc.perform(get("/usuarios/me")
                        .header("Authorization", "Bearer token.invalido.aqui"))
                .andExpect(status().isForbidden());

        // Cadastra, faz login e exclui logicamente a conta no banco em seguida
        String payloadRegistro = """
                {
                  "nome": "Conta",
                  "sobrenome": "Excluida",
                  "email": "excluida@exemplo.com",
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
                                { "email": "excluida@exemplo.com", "senha": "SenhaForte123" }
                                """))
                .andReturn();

        String token = extrairCampoJson(loginResult.getResponse().getContentAsString(), "token");

        Usuario usuario = usuarioRepository.findByEmailAndStatusNot("excluida@exemplo.com", StatusUsuario.EXCLUIDO)
                .orElseThrow();
        usuario.excluirLogicamente(Instant.now());
        usuarioRepository.save(usuario);

        // Token ainda esta no prazo, mas JwtAuthFilter barra imediatamente porque estaAtivo() == false
        mockMvc.perform(get("/usuarios/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        // Nova tentativa de login tambem deve retornar 401 ProblemDetail (usuario excluido e ignorado)
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "excluida@exemplo.com", "senha": "SenhaForte123" }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:credenciais-invalidas"));
    }

    @Test
    @DisplayName("GET /usuarios/me/punicoes deve retornar vazio, ativo, expirada e revogada somente para o usuario autenticado")
    void deveConsultarPropriasPunicoes() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nome("Punido").sobrenome("Usuario").email("punido@exemplo.com")
                .senhaHash("{bcrypt}hash").status(StatusUsuario.ATIVO)
                .papeisGlobais(java.util.Set.of(PapelGlobal.USUARIO)).build());

        Usuario outro = usuarioRepository.save(Usuario.builder()
                .nome("Outro").sobrenome("Usuario").email("outro@exemplo.com")
                .senhaHash("{bcrypt}hash").status(StatusUsuario.ATIVO)
                .papeisGlobais(java.util.Set.of(PapelGlobal.USUARIO)).build());

        Punicao ativa = punicaoRepository.save(Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(usuario.getId())
                .tipo(TipoPunicao.LIMITACAO).restricao(RestricaoFuncional.CRIAR_ORGANIZACAO)
                .motivo("Restricao ativa").aplicadoPorId(outro.getId())
                .expiraEm(Instant.now().plusSeconds(86400)).ativa(true).build());

        Punicao revogada = punicaoRepository.save(Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(usuario.getId())
                .tipo(TipoPunicao.ADVERTENCIA).motivo("Advertencia revogada")
                .aplicadoPorId(outro.getId()).ativa(false)
                .revogadaEm(Instant.now()).revogadaPorId(outro.getId())
                .motivoRevogacao("Revisada").build());

        punicaoRepository.save(Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(outro.getId())
                .tipo(TipoPunicao.ADVERTENCIA).motivo("Nao pertence ao usuario")
                .aplicadoPorId(outro.getId()).ativa(true).build());

        String token = "Bearer " + jwtService.gerarToken(usuario.getId(), usuario.getPapeisGlobais());

        mockMvc.perform(get("/usuarios/me/punicoes").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.strikes").value(1))
                .andExpect(jsonPath("$.punicoes.length()").value(2))
                .andExpect(jsonPath("$.punicoes[?(@.id == '" + ativa.getId() + "')].ativa").value(true))
                .andExpect(jsonPath("$.punicoes[?(@.id == '" + revogada.getId() + "')].ativa").value(false))
                .andExpect(jsonPath("$.punicoes[?(@.id == '" + revogada.getId() + "')].status").value("REVOGADA"));

        mockMvc.perform(get("/usuarios/me/punicoes"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Deve retornar lista vazia de punicoes para usuario sem sancoes")
    void deveRetornarPunicoesVazias() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nome("Sem").sobrenome("Punicao").email("limpo@exemplo.com")
                .senhaHash("{bcrypt}hash").status(StatusUsuario.ATIVO)
                .papeisGlobais(java.util.Set.of(PapelGlobal.USUARIO)).build());

        String token = "Bearer " + jwtService.gerarToken(usuario.getId(), usuario.getPapeisGlobais());

        mockMvc.perform(get("/usuarios/me/punicoes").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.strikes").value(0))
                .andExpect(jsonPath("$.punicoes.length()").value(0));
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail 400 Bad Request quando o JSON enviado estiver malformado")
    void deveRetornarBadRequestParaJsonMalformado() throws Exception {
        String jsonQuebrado = "{ \"email\": \"Vinicius@exemplo.com\", ";

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonQuebrado))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:requisicao-invalida"))
                .andExpect(jsonPath("$.title").value("Corpo da requisicao invalido"));
    }

    @Test
    @DisplayName("PATCH /usuarios/me deve atualizar apenas nome/sobrenome do proprio usuario autenticado")
    void deveAtualizarOMeuPerfil() throws Exception {
        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Nome",
                                  "sobrenome": "Antigo",
                                  "email": "eu@exemplo.com",
                                  "senha": "SenhaForte123"
                                }
                                """))
                .andExpect(status().isCreated());

        MvcResult login = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "eu@exemplo.com", "senha": "SenhaForte123" }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = extrairCampoJson(login.getResponse().getContentAsString(), "token");

        mockMvc.perform(patch("/usuarios/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "  Novo Nome  ", "sobrenome": "Novo Sobrenome" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Novo Nome"))
                .andExpect(jsonPath("$.sobrenome").value("Novo Sobrenome"))
                .andExpect(jsonPath("$.email").value("eu@exemplo.com"))
                .andExpect(jsonPath("$.status").value("ATIVO"));

        // Persistencia: o GET /usuarios/me subsequente confirma a alteracao
        mockMvc.perform(get("/usuarios/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Novo Nome"));
    }

    @Test
    @DisplayName("PATCH /usuarios/me sem token deve ser bloqueado e com nome invalido deve retornar 400")
    void deveValidarAtualizacaoDePerfil() throws Exception {
        // Sem token: 403 (mesma barreira das demais rotas /usuarios/**)
        mockMvc.perform(patch("/usuarios/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Alguem", "sobrenome": "La" }
                                """))
                .andExpect(status().isForbidden());

        // Usuario autenticado com campos invalidos: 400 + mapa de erros
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nome("Nome").sobrenome("Valido").email("validador@exemplo.com")
                .senhaHash("{bcrypt}hash").status(StatusUsuario.ATIVO)
                .papeisGlobais(java.util.Set.of(PapelGlobal.USUARIO)).build());
        String token = "Bearer " + jwtService.gerarToken(usuario.getId(), usuario.getPapeisGlobais());

        mockMvc.perform(patch("/usuarios/me")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "", "sobrenome": "   " }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:validacao"))
                .andExpect(jsonPath("$.erros.nome").exists())
                .andExpect(jsonPath("$.erros.sobrenome").exists());
    }

    private String extrairCampoJson(String json, String campo) {
        String chave = "\"" + campo + "\":\"";
        int inicio = json.indexOf(chave) + chave.length();
        int fim = json.indexOf("\"", inicio);
        return json.substring(inicio, fim);
    }
}