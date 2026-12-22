package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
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

    private Usuario dono;
    private Usuario convidado;
    private Usuario admin;
    private String tokenDono;
    private String tokenConvidado;
    private String tokenAdmin;

    @BeforeEach
    void setup() {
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
    @DisplayName("Fluxo complementar: listar minhas, alterar nome, recusar convite, transferir posse, sair e listar todas como admin")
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

        // 2. Listar minhas organizacoes
        mockMvc.perform(get("/organizacoes/minhas")
                        .header("Authorization", tokenDono))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].organizacaoId").value(orgId))
                .andExpect(jsonPath("$[0].ehDono").value(true));

        // 3. Alterar nome
        mockMvc.perform(patch("/organizacoes/" + orgId + "/nome")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Clinica Atualizada" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Clinica Atualizada"));

        // 4. Enviar convite e recusar
        MvcResult conviteRecusarRes = mockMvc.perform(post("/organizacoes/" + orgId + "/convites")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "emailConvidado": "conv@exemplo.com", "papel": "ATENDENTE" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String conviteRecusarId = extrairCampo(conviteRecusarRes.getResponse().getContentAsString(), "id");

        mockMvc.perform(post("/convites/" + conviteRecusarId + "/recusar")
                        .header("Authorization", tokenConvidado))
                .andExpect(status().isNoContent());

        // 5. Enviar novo convite e aceitar para poder transferir a posse depois
        MvcResult conviteAceitarRes = mockMvc.perform(post("/organizacoes/" + orgId + "/convites")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "emailConvidado": "conv@exemplo.com", "papel": "GERENCIA" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String conviteAceitarId = extrairCampo(conviteAceitarRes.getResponse().getContentAsString(), "id");

        mockMvc.perform(post("/convites/" + conviteAceitarId + "/aceitar")
                        .header("Authorization", tokenConvidado))
                .andExpect(status().isNoContent());

        // 6. Transferir posse para o convidado
        mockMvc.perform(post("/organizacoes/" + orgId + "/transferir-posse")
                        .header("Authorization", tokenDono)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "novoDonoUsuarioId": "%s", "senhaAtual": "Senha123" }
                                """.formatted(convidado.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donoId").value(convidado.getId().toString()));

        // 7. Antigo dono agora pode sair da organizacao
        mockMvc.perform(delete("/organizacoes/" + orgId + "/membros/me")
                        .header("Authorization", tokenDono))
                .andExpect(status().isNoContent());

        // 8. Admin lista todas as organizacoes
        mockMvc.perform(get("/admin/organizacoes")
                        .header("Authorization", tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("Clinica Atualizada"));
    }
}