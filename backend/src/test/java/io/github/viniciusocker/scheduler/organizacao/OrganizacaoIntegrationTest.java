package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.notificacao.NotificacaoRepository;
import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrganizacaoIntegrationTest {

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
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private NotificacaoRepository notificacaoRepository;

    private Usuario dono;
    private Usuario convidado;
    private Usuario admin;
    private String tokenDono;
    private String tokenConvidado;
    private String tokenAdmin;

    @BeforeEach
    void setup() {
        notificacaoRepository.deleteAll();
        auditoriaRepository.deleteAll();
        conviteRepository.deleteAll();
        membroRepository.deleteAll();
        organizacaoRepository.deleteAll();
        usuarioRepository.deleteAll();

        dono = usuarioRepository.save(Usuario.builder()
                .nome("Dono").sobrenome("Silva").email("dono@exemplo.com")
                .senhaHash(passwordEncoder.encode("Senha123")).status(StatusUsuario.ATIVO)
                .papeisGlobais(Set.of(PapelGlobal.USUARIO)).build());
        convidado = usuarioRepository.save(Usuario.builder()
                .nome("Conv").sobrenome("Souza").email("conv@exemplo.com")
                .senhaHash(passwordEncoder.encode("Senha123")).status(StatusUsuario.ATIVO)
                .papeisGlobais(Set.of(PapelGlobal.USUARIO)).build());
        admin = usuarioRepository.save(Usuario.builder()
                .nome("Admin").sobrenome("Root").email("admin@exemplo.com")
                .senhaHash(passwordEncoder.encode("Senha123")).status(StatusUsuario.ATIVO)
                .papeisGlobais(Set.of(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN)).build());

        tokenDono = "Bearer " + jwtService.gerarToken(dono.getId(), dono.getPapeisGlobais());
        tokenConvidado = "Bearer " + jwtService.gerarToken(convidado.getId(), convidado.getPapeisGlobais());
        tokenAdmin = "Bearer " + jwtService.gerarToken(admin.getId(), admin.getPapeisGlobais());
    }

    @Test
    @DisplayName("Fluxo completo: criar org, convidar, aceitar, consultar auditoria, excluir com senha e restaurar como admin")
    void deveExecutarFluxoCompletoDeOrganizacao() throws Exception {
        // 1. Criar organizacao
        MvcResult createRes = mockMvc.perform(post("/organizacoes")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Clinica Vida" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Clinica Vida"))
                .andReturn();

        String orgId = extrairCampo(createRes.getResponse().getContentAsString(), "id");

        // 2. Enviar convite
        MvcResult conviteRes = mockMvc.perform(post("/organizacoes/" + orgId + "/convites")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "emailConvidado": "conv@exemplo.com", "papel": "SECRETARIA" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String conviteId = extrairCampo(conviteRes.getResponse().getContentAsString(), "id");

        // 3. Convidado aceita
        mockMvc.perform(post("/convites/" + conviteId + "/aceitar")
                        .header("Authorization", tokenConvidado))
                .andExpect(status().isNoContent());

        // 4. Dono consulta auditoria (criacao, convite enviado, convite aceito)
        mockMvc.perform(get("/organizacoes/" + orgId + "/auditoria")
                        .header("Authorization", tokenDono))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // 5. Dono exclui logicamente com senha
        mockMvc.perform(delete("/organizacoes/" + orgId)
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "senhaAtual": "Senha123" }
                                """))
                .andExpect(status().isNoContent());

        // 6. Admin restaura organizacao
        mockMvc.perform(post("/admin/organizacoes/" + orgId + "/restaurar")
                        .header("Authorization", tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATIVA"));

    }

    private String extrairCampo(String json, String campo) {
        String chave = "\"" + campo + "\":\"";
        int inicio = json.indexOf(chave) + chave.length();
        int fim = json.indexOf("\"", inicio);
        return json.substring(inicio, fim);
    }

    @Test
    @DisplayName("IAM admin: renomear organizacao como admin global (200 + auditoria), 404 e 400 validados")
    void adminGlobalPodeRenomearOrganizacao() throws Exception {
        MvcResult createRes = mockMvc.perform(post("/organizacoes")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Clinica Original" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String orgId = extrairCampo(createRes.getResponse().getContentAsString(), "id");

        // Admin global (SYSADMIN) renomeia sem ser dono/membro
        mockMvc.perform(patch("/admin/organizacoes/" + orgId)
                        .header("Authorization", tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Clinica Renomeada" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Clinica Renomeada"));

        // Auditoria registra a acao NOME_ALTERADO
        mockMvc.perform(get("/organizacoes/" + orgId + "/auditoria")
                        .header("Authorization", tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.acao == 'NOME_ALTERADO')]").exists());

        // Organizacao inexistente -> 404
        mockMvc.perform(patch("/admin/organizacoes/" + UUID.randomUUID())
                        .header("Authorization", tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Qualquer" }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:organizacao-nao-encontrada"));

        // Nome invalido (curto) -> 400 de validacao
        mockMvc.perform(patch("/admin/organizacoes/" + orgId)
                        .header("Authorization", tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "A" }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Convite para usuario existente gera notificacao CONVITE_RECEBIDO no sino do convidado")
    void conviteParaUsuarioExistenteDeveNotificar() throws Exception {
        MvcResult createRes = mockMvc.perform(post("/organizacoes")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Clinica Convite" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String orgId = extrairCampo(createRes.getResponse().getContentAsString(), "id");

        mockMvc.perform(post("/organizacoes/" + orgId + "/convites")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "emailConvidado": "conv@exemplo.com", "papel": "ATENDENTE" }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/usuarios/me/notificacoes").header("Authorization", tokenConvidado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.naoLidas").value(1))
                .andExpect(jsonPath("$.notificacoes[0].tipo").value("CONVITE_RECEBIDO"))
                .andExpect(jsonPath("$.notificacoes[0].titulo").value("Convite recebido"))
                .andExpect(jsonPath("$.notificacoes[0].mensagem",
                        org.hamcrest.Matchers.containsString("Atendente")));
    }

    @Test
    @DisplayName("Fluxo complementar: listar minhas, detalhes, alterar nome, convites (listar/cancelar/recusar/me), membros (listar/papel/remover), transferir posse, sair e listar todas como admin")
    void deveExecutarFluxoComplementarDeEndpoints() throws Exception {
        // 1. Criar organizacao
        MvcResult createRes = mockMvc.perform(post("/organizacoes")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Clinica Inicial" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String orgId = extrairCampo(createRes.getResponse().getContentAsString(), "id");

        // 2. Listar minhas organizacoes (paginado + filtro por nome)
        mockMvc.perform(get("/organizacoes/minhas")
                        .param("nome", "Inicial")
                        .header("Authorization", tokenDono))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].organizacaoId").value(orgId))
                .andExpect(jsonPath("$.content[0].ehDono").value(true));

        // 3. Buscar detalhes da organizacao
        mockMvc.perform(get("/organizacoes/" + orgId)
                        .header("Authorization", tokenDono))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orgId))
                .andExpect(jsonPath("$.meuPapel").value("GERENCIA"))
                .andExpect(jsonPath("$.ehDono").value(true));

        // 4. Alterar nome
        mockMvc.perform(patch("/organizacoes/" + orgId + "/nome")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Clinica Atualizada" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Clinica Atualizada"));

        // 5. Enviar convite, listar na org e cancelar
        MvcResult conviteCancelarRes = mockMvc.perform(post("/organizacoes/" + orgId + "/convites")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "emailConvidado": "conv@exemplo.com", "papel": "SECRETARIA" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String conviteCancelarId = extrairCampo(conviteCancelarRes.getResponse().getContentAsString(), "id");

        mockMvc.perform(get("/organizacoes/" + orgId + "/convites")
                        .param("status", "PENDENTE")
                        .header("Authorization", tokenDono))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(conviteCancelarId));

        mockMvc.perform(delete("/organizacoes/" + orgId + "/convites/" + conviteCancelarId)
                        .header("Authorization", tokenDono))
                .andExpect(status().isNoContent());

        // 6. Enviar convite, listar em /convites/me e recusar
        MvcResult conviteRecusarRes = mockMvc.perform(post("/organizacoes/" + orgId + "/convites")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "emailConvidado": "conv@exemplo.com", "papel": "ATENDENTE" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String conviteRecusarId = extrairCampo(conviteRecusarRes.getResponse().getContentAsString(), "id");

        mockMvc.perform(get("/convites/me")
                        .header("Authorization", tokenConvidado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(conviteRecusarId));

        mockMvc.perform(post("/convites/" + conviteRecusarId + "/recusar")
                        .header("Authorization", tokenConvidado))
                .andExpect(status().isNoContent());

        // 7. Enviar novo convite e aceitar para gerir membro e transferir posse
        MvcResult conviteAceitarRes = mockMvc.perform(post("/organizacoes/" + orgId + "/convites")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "emailConvidado": "conv@exemplo.com", "papel": "SECRETARIA" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String conviteAceitarId = extrairCampo(conviteAceitarRes.getResponse().getContentAsString(), "id");

        mockMvc.perform(post("/convites/" + conviteAceitarId + "/aceitar")
                        .header("Authorization", tokenConvidado))
                .andExpect(status().isNoContent());

        // 8. Listar/buscar membros da organizacao
        mockMvc.perform(get("/organizacoes/" + orgId + "/membros")
                        .param("termo", "conv")
                        .header("Authorization", tokenDono))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("conv@exemplo.com"))
                .andExpect(jsonPath("$.content[0].papel").value("SECRETARIA"));

        // 9. Alterar papel do membro
        mockMvc.perform(patch("/organizacoes/" + orgId + "/membros/" + convidado.getId() + "/papel")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "papel": "GERENCIA" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value("GERENCIA"));

        // 10. Transferir posse para o convidado
        mockMvc.perform(post("/organizacoes/" + orgId + "/transferir-posse")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "novoDonoUsuarioId": "%s", "senhaAtual": "Senha123" }
                                """.formatted(convidado.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donoId").value(convidado.getId().toString()));

        // 11. Antigo dono agora pode sair da organizacao
        mockMvc.perform(delete("/organizacoes/" + orgId + "/membros/me")
                        .header("Authorization", tokenDono))
                .andExpect(status().isNoContent());

        // 12. Admin lista todas as organizacoes (paginado + filtro)
        mockMvc.perform(get("/admin/organizacoes")
                        .param("nome", "Atualizada")
                        .param("status", "ATIVA")
                        .header("Authorization", tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].nome").value("Clinica Atualizada"));

        // 12.1. Novo dono convida admin, admin aceita e novo dono remove o admin
        MvcResult conviteRemoverRes = mockMvc.perform(post("/organizacoes/" + orgId + "/convites")
                        .header("Authorization", tokenConvidado)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        { "emailConvidado": "admin@exemplo.com", "papel": "ATENDENTE" }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        String conviteRemoverId = extrairCampo(conviteRemoverRes.getResponse().getContentAsString(), "id");

        mockMvc.perform(post("/convites/" + conviteRemoverId + "/aceitar")
                        .header("Authorization", tokenAdmin))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/organizacoes/" + orgId + "/membros/" + admin.getId())
                        .header("Authorization", tokenConvidado))
                .andExpect(status().isNoContent());
    }
}