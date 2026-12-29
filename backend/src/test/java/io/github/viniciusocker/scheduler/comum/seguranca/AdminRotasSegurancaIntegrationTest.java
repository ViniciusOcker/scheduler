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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
}
