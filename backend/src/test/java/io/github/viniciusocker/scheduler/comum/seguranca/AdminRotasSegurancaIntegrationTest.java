package io.github.viniciusocker.scheduler.comum.seguranca;

import io.github.viniciusocker.scheduler.notificacao.NotificacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.ConviteOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.StatusOrganizacao;
import io.github.viniciusocker.scheduler.punicao.PunicaoRepository;
import io.github.viniciusocker.scheduler.punicao.TipoPunicao;
import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminRotasSegurancaIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private OrganizacaoRepository organizacaoRepository;
    @Autowired
    private PunicaoRepository punicaoRepository;
    @Autowired
    private AuditoriaOrganizacaoRepository auditoriaRepository;
    @Autowired
    private ConviteOrganizacaoRepository conviteRepository;
    @Autowired
    private MembroOrganizacaoRepository membroRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private NotificacaoRepository notificacaoRepository;

    private String tokenComum;
    private String tokenAuditor;
    private String tokenOperador;
    private String tokenSysadmin;

    @BeforeEach
    void setup() {
        notificacaoRepository.deleteAll();
        punicaoRepository.deleteAll();
        auditoriaRepository.deleteAll();
        conviteRepository.deleteAll();
        membroRepository.deleteAll();
        organizacaoRepository.deleteAll();
        usuarioRepository.deleteAll();

        tokenComum = criarUsuarioEgerarToken("comum@exemplo.com", PapelGlobal.USUARIO);
        tokenAuditor = criarUsuarioEgerarToken("auditor@exemplo.com", PapelGlobal.AUDITOR);
        tokenOperador = criarUsuarioEgerarToken("operador@exemplo.com", PapelGlobal.OPERADOR);
        tokenSysadmin = criarUsuarioEgerarToken("sysadmin@exemplo.com", PapelGlobal.SYSADMIN);
    }

    private String criarUsuarioEgerarToken(String email, PapelGlobal papel) {
        java.util.Set<PapelGlobal> papeis = papel == PapelGlobal.USUARIO
                ? Set.of(PapelGlobal.USUARIO)
                : Set.of(PapelGlobal.USUARIO, papel);

        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nome(email.split("@")[0]).sobrenome("Teste").email(email)
                .senhaHash(passwordEncoder.encode("Senha123"))
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(new java.util.HashSet<>(papeis))
                .build());
        return "Bearer " + jwtService.gerarToken(usuario.getId(), usuario.getPapeisGlobais());
    }

    @ParameterizedTest
    @EnumSource(value = PapelGlobal.class, names = {"USUARIO", "AUDITOR", "OPERADOR", "SYSADMIN"})
    @DisplayName("Rotas administrativas devem ser negadas sem credencial Bearer")
    void deveExigirAutenticacaoEmRotasAdmin(PapelGlobal papel) throws Exception {
        mockMvc.perform(get("/admin/usuarios")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/organizacoes")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/punicoes?tipoAlvo=USUARIO&alvoId=" + UUID.randomUUID()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/sistema/check")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Usuario comum deve receber 403 em todas as rotas administrativas")
    void usuarioComumDeveSerNegadoEmRotasAdmin() throws Exception {
        mockMvc.perform(get("/admin/usuarios").header("Authorization", tokenComum)).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/organizacoes").header("Authorization", tokenComum)).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/punicoes?tipoAlvo=USUARIO&alvoId=" + UUID.randomUUID()).header("Authorization", tokenComum)).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/sistema/check").header("Authorization", tokenComum)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("AUDITOR acessa usuarios/organizacoes mas e bloqueado em punicoes/restauracao/sistema")
    void auditorDeveSerBloqueadoEmRotasRestritas() throws Exception {
        mockMvc.perform(get("/admin/usuarios").header("Authorization", tokenAuditor)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/organizacoes").header("Authorization", tokenAuditor)).andExpect(status().isOk());

        mockMvc.perform(get("/admin/punicoes?tipoAlvo=USUARIO&alvoId=" + UUID.randomUUID())
                        .header("Authorization", tokenAuditor)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/punicoes").header("Authorization", tokenAuditor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoAlvo":"USUARIO","alvoId":"%s","tipo":"ADVERTENCIA","motivo":"Teste"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/organizacoes/" + UUID.randomUUID() + "/restaurar")
                        .header("Authorization", tokenAuditor)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/punicoes/" + UUID.randomUUID() + "/perdoar")
                        .header("Authorization", tokenAuditor)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivoPerdao":"Tentativa de perdao"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/sistema/check").header("Authorization", tokenAuditor)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("OPERADOR gerencia punicoes/restauracao mas nao acessa sistema")
    void operadorDeveGerenciarPunicoesMasNaoAcessarSistema() throws Exception {
        mockMvc.perform(get("/admin/usuarios").header("Authorization", tokenOperador)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/punicoes?tipoAlvo=USUARIO&alvoId=" + UUID.randomUUID())
                        .header("Authorization", tokenOperador)).andExpect(status().isOk());

        mockMvc.perform(post("/admin/punicoes").header("Authorization", tokenOperador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoAlvo":"USUARIO","alvoId":"%s","tipo":"ADVERTENCIA","motivo":"Uso inadequado"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value(TipoPunicao.ADVERTENCIA.name()))
                .andExpect(jsonPath("$.ativa").value(true));

        mockMvc.perform(post("/admin/organizacoes/" + UUID.randomUUID() + "/restaurar")
                        .header("Authorization", tokenOperador)).andExpect(status().isNotFound());
        // Perdoar passa pela seguranca (OPERADOR) e chega a regra de negocio: punicao inexistente => 422
        mockMvc.perform(post("/admin/punicoes/" + UUID.randomUUID() + "/perdoar")
                        .header("Authorization", tokenOperador)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivoPerdao":"Revisao de punicao"}
                                """))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/admin/sistema/check").header("Authorization", tokenOperador)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("SYSADMIN acessa todas as rotas administrativas")
    void sysadminDeveTerAcessoIrrestrito() throws Exception {
        mockMvc.perform(get("/admin/usuarios").header("Authorization", tokenSysadmin)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/organizacoes").header("Authorization", tokenSysadmin)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/punicoes?tipoAlvo=USUARIO&alvoId=" + UUID.randomUUID())
                        .header("Authorization", tokenSysadmin)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/sistema/check").header("Authorization", tokenSysadmin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").isNotEmpty());
        mockMvc.perform(post("/admin/organizacoes/" + UUID.randomUUID() + "/restaurar")
                        .header("Authorization", tokenSysadmin)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Token adulterado nao deve conceder acesso administrativo")
    void tokenAdulteradoDeveSerNegado() throws Exception {
        mockMvc.perform(get("/admin/usuarios").header("Authorization", "Bearer token.invalido.aqui"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("SYSADMIN restaura organizacao excluida dentro da janela de 30 dias")
    void deveRestaurarOrganizacaoComoSysadmin() throws Exception {
        Usuario dono = usuarioRepository.findByEmailAndStatusNot("comum@exemplo.com", StatusUsuario.EXCLUIDO).orElseThrow();
        UUID orgId = UUID.randomUUID();
        Organizacao organizacao = organizacaoRepository.save(Organizacao.builder()
                .nome("Clinica Excluida")
                .dono(dono)
                .status(StatusOrganizacao.EXCLUIDA)
                .excluidaEm(Instant.now().minusSeconds(60))
                .exclusaoFisicaPrevistaPara(Instant.now().plusSeconds(86400))
                .build());
        organizacaoRepository.flush();

        mockMvc.perform(post("/admin/organizacoes/" + organizacao.getId() + "/restaurar")
                        .header("Authorization", tokenSysadmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATIVA"));
    }

    // ------------------------------------------------- IAM embutido (temporario)

    @Test
    @DisplayName("IAM usuarios: AUDITOR negado; OPERADOR cria/edita mas nao gerencia papeis; SYSADMIN gerencia papeis")
    void iamUsuariosDeveRespeitarPapeis() throws Exception {
        Usuario comum = usuarioRepository.findByEmailAndStatusNot("comum@exemplo.com", StatusUsuario.EXCLUIDO)
                .orElseThrow();

        String corpoCriacao = """
                {"nome":"Novo","sobrenome":"Usuario","email":"novo-iam@exemplo.com","senha":"SenhaForte123"}
                """;

        // AUDITOR: sem acesso de escrita ao IAM de usuarios
        mockMvc.perform(post("/admin/usuarios").header("Authorization", tokenAuditor)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(corpoCriacao))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/admin/usuarios/" + comum.getId()).header("Authorization", tokenAuditor)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Qualquer","sobrenome":"Nome"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/admin/usuarios/" + comum.getId() + "/papeis").header("Authorization", tokenAuditor)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"papeis":["USUARIO","AUDITOR"]}
                                """))
                .andExpect(status().isForbidden());

        // OPERADOR: cria e edita dados basicos, mas nao gerencia papeis
        mockMvc.perform(post("/admin/usuarios").header("Authorization", tokenOperador)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(corpoCriacao))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("novo-iam@exemplo.com"))
                .andExpect(jsonPath("$.papeisGlobais[?(@ == 'USUARIO')]").exists());

        mockMvc.perform(patch("/admin/usuarios/" + comum.getId()).header("Authorization", tokenOperador)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Comum","sobrenome":"Editado"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Comum"));

        mockMvc.perform(patch("/admin/usuarios/" + comum.getId() + "/papeis").header("Authorization", tokenOperador)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"papeis":["USUARIO","AUDITOR"]}
                                """))
                .andExpect(status().isForbidden());

        // SYSADMIN: gerencia papeis (substitui mantendo o papel base USUARIO)
        mockMvc.perform(patch("/admin/usuarios/" + comum.getId() + "/papeis").header("Authorization", tokenSysadmin)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"papeis":["USUARIO","AUDITOR"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papeisGlobais.length()").value(2))
                .andExpect(jsonPath("$.papeisGlobais[?(@ == 'USUARIO')]").exists())
                .andExpect(jsonPath("$.papeisGlobais[?(@ == 'AUDITOR')]").exists());
    }

    @Test
    @DisplayName("IAM organizacoes: PATCH renomear — AUDITOR negado; OPERADOR/SYSADMIN atravessam a seguranca")
    void iamOrganizacoesDeveRespeitarPapeis() throws Exception {
        UUID orgInexistente = UUID.randomUUID();
        String corpo = """
                {"nome":"Clinica Renomeada"}
                """;

        mockMvc.perform(patch("/admin/organizacoes/" + orgInexistente).header("Authorization", tokenAuditor)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isForbidden());

        // OPERADOR e SYSADMIN atravessam o matcher e recebem 404 (organizacao inexistente)
        mockMvc.perform(patch("/admin/organizacoes/" + orgInexistente).header("Authorization", tokenOperador)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/admin/organizacoes/" + orgInexistente).header("Authorization", tokenSysadmin)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isNotFound());

        // Renomeacao real como OPERADOR
        Usuario dono = usuarioRepository.findByEmailAndStatusNot("comum@exemplo.com", StatusUsuario.EXCLUIDO)
                .orElseThrow();
        Organizacao organizacao = organizacaoRepository.save(Organizacao.builder()
                .nome("Clinica IAM").dono(dono).build());

        mockMvc.perform(patch("/admin/organizacoes/" + organizacao.getId()).header("Authorization", tokenOperador)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Clinica Renomeada"));
    }

    @Test
    @DisplayName("O IAM embutido nao deve expor exclusao: DELETE e rejeitado e o registro permanece")
    void naoDeveExporDeleteDeUsuariosOuOrganizacoes() throws Exception {
        // Nao existe mapping DELETE em /admin/usuarios/** nem /admin/organizacoes/**:
        // a requisicao cai em HttpRequestMethodNotSupportedException, que o handler
        // generico da aplicacao mapeia para 500 (comportamento existente). O ponto
        // do teste e a ausencia de resposta de sucesso e a permanencia do registro.
        Usuario alvo = usuarioRepository.findByEmailAndStatusNot("comum@exemplo.com", StatusUsuario.EXCLUIDO)
                .orElseThrow();

        mockMvc.perform(delete("/admin/usuarios/" + alvo.getId())
                        .header("Authorization", tokenSysadmin))
                .andExpect(status().is5xxServerError());

        assertTrue(usuarioRepository.findById(alvo.getId()).isPresent(),
                "Usuario nao pode ser excluido pelo IAM admin");

        mockMvc.perform(delete("/admin/organizacoes/" + UUID.randomUUID())
                        .header("Authorization", tokenSysadmin))
                .andExpect(status().is5xxServerError());
    }

    @Test
    @DisplayName("Fluxo IAM: criar usuario, login com a senha, promover a SYSADMIN e acessar rota restrita com novo token")
    void fluxoIamCriacaoPromocaoELogin() throws Exception {
        mockMvc.perform(post("/admin/usuarios").header("Authorization", tokenSysadmin)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Promovido","sobrenome":"Usuario","email":"promovido@exemplo.com","senha":"SenhaForte123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.papeisGlobais[?(@ == 'USUARIO')]").exists());

        // Login com a senha definida na criacao (BCrypt reutilizado do fluxo publico)
        String tokenSimples = extrairTokenDoLogin("promovido@exemplo.com", "SenhaForte123");
        mockMvc.perform(get("/admin/usuarios").header("Authorization", "Bearer " + tokenSimples))
                .andExpect(status().isForbidden());

        // Promocao a SYSADMIN pelo IAM
        Usuario promovido = usuarioRepository.findByEmailAndStatusNot("promovido@exemplo.com", StatusUsuario.EXCLUIDO)
                .orElseThrow();
        mockMvc.perform(patch("/admin/usuarios/" + promovido.getId() + "/papeis").header("Authorization", tokenSysadmin)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"papeis":["USUARIO","SYSADMIN"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papeisGlobais[?(@ == 'SYSADMIN')]").exists());

        // Novo login emite token com o papel atualizado -> acesso a rota exclusiva de SYSADMIN
        String tokenPromovido = extrairTokenDoLogin("promovido@exemplo.com", "SenhaForte123");
        mockMvc.perform(get("/admin/sistema/check").header("Authorization", "Bearer " + tokenPromovido))
                .andExpect(status().isOk());
    }

    private String extrairTokenDoLogin(String email, String senha) throws Exception {
        String corpo = mockMvc.perform(post("/auth/login")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","senha":"%s"}
                                """.formatted(email, senha)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\"token\":\"([^\"]+)\"")
                .matcher(corpo);
        return matcher.find() ? matcher.group(1) : "";
    }
}
