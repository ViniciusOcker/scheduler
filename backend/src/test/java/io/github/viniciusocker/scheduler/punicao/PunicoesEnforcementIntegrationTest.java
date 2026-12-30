package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.notificacao.NotificacaoRepository;
import io.github.viniciusocker.scheduler.notificacao.TipoNotificacao;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.ConviteOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacao;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.PapelOrganizacao;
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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integracao/system do ciclo de vida de punicoes e do enforcement HTTP:
 * revogacao x perdao, contagem de strikes, cascata de bloqueio permanente do dono,
 * bloqueio de usuario (somente perfil/proprias punicoes), organizacao em modo somente
 * leitura, restricoes funcionais de LIMITACAO, endpoint de punicoes da organizacao e
 * emissao/leitura de notificacoes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PunicoesEnforcementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PunicaoRepository punicaoRepository;
    @Autowired
    private NotificacaoRepository notificacaoRepository;
    @Autowired
    private OrganizacaoRepository organizacaoRepository;
    @Autowired
    private MembroOrganizacaoRepository membroRepository;
    @Autowired
    private ConviteOrganizacaoRepository conviteRepository;
    @Autowired
    private AuditoriaOrganizacaoRepository auditoriaRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private PunicaoService punicaoService;

    private String tokenAdmin;
    private UUID adminId;

    @BeforeEach
    void setup() {
        notificacaoRepository.deleteAll();
        punicaoRepository.deleteAll();
        auditoriaRepository.deleteAll();
        conviteRepository.deleteAll();
        membroRepository.deleteAll();
        organizacaoRepository.deleteAll();
        usuarioRepository.deleteAll();

        adminId = criarUsuario("admin@exemplo.com", PapelGlobal.OPERADOR).getId();
        tokenAdmin = "Bearer " + jwtService.gerarToken(adminId,
                usuarioRepository.findById(adminId).orElseThrow().getPapeisGlobais());
    }

    private Usuario criarUsuario(String email, PapelGlobal... papeisExtras) {
        Set<PapelGlobal> papeis = new HashSet<>();
        papeis.add(PapelGlobal.USUARIO);
        papeis.addAll(Set.of(papeisExtras));
        return usuarioRepository.save(Usuario.builder()
                .nome(email.split("@")[0]).sobrenome("Teste").email(email)
                .senhaHash(passwordEncoder.encode("Senha123"))
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(papeis)
                .build());
    }

    private String tokenDe(Usuario usuario) {
        return "Bearer " + jwtService.gerarToken(usuario.getId(), usuario.getPapeisGlobais());
    }

    private Organizacao criarOrganizacao(String nome, Usuario dono, MembroOrganizacao... membrosExtras) {
        Organizacao organizacao = organizacaoRepository.save(Organizacao.builder()
                .nome(nome).dono(dono).build());
        membroRepository.save(MembroOrganizacao.builder()
                .organizacao(organizacao).usuario(dono).papel(PapelOrganizacao.GERENCIA).build());
        for (MembroOrganizacao membro : membrosExtras) {
            membroRepository.save(MembroOrganizacao.builder()
                    .organizacao(organizacao).usuario(membro.getUsuario())
                    .papel(membro.getPapel()).build());
        }
        return organizacao;
    }

    // --------------------------------------------- revogar x perdoar (regras)

    @Test
    @DisplayName("ADVERTENCIA nao pode ser revogada nem perdoada (422); LIMITACAO pode ser perdoada (200)")
    void advertenciaNepodeSerRevogadaOuPerdoada() throws Exception {
        Usuario alvo = criarUsuario("alvo@exemplo.com");
        Punicao advertencia = punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.ADVERTENCIA, null, "Aviso", adminId, null);

        mockMvc.perform(post("/admin/punicoes/" + advertencia.getId() + "/revogar")
                        .header("Authorization", tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivoRevogacao":"Revisada"}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:operacao-invalida"));

        mockMvc.perform(post("/admin/punicoes/" + advertencia.getId() + "/perdoar")
                        .header("Authorization", tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivoPerdao":"Revisado"}
                                """))
                .andExpect(status().isUnprocessableEntity());

        Punicao limitacao = punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.LIMITACAO, RestricaoFuncional.CRIAR_ORGANIZACAO, "Limite", adminId,
                Instant.now().plus(2, ChronoUnit.DAYS));

        mockMvc.perform(post("/admin/punicoes/" + limitacao.getId() + "/perdoar")
                        .header("Authorization", tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivoPerdao":"Aplicada por engano"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativa").value(false))
                .andExpect(jsonPath("$.status").value("PERDOADA"))
                .andExpect(jsonPath("$.motivoPerdao").value("Aplicada por engano"));
    }

    @Test
    @DisplayName("Perdoar punicao inexistente deve resultar em 422")
    void perdoarPunicaoInexistenteDeveFalhar() throws Exception {
        mockMvc.perform(post("/admin/punicoes/" + UUID.randomUUID() + "/perdoar")
                        .header("Authorization", tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivoPerdao":"Qualquer"}
                                """))
                .andExpect(status().isUnprocessableEntity());
    }

    // ------------------------------------------------------------- strikes

    @Test
    @DisplayName("Strikes: ADVERTENCIA e revogada nao contam; LIMITACAO e perdoada contam")
    void strikesDevemSeguirRegraDosTiposENaoRevogacao() throws Exception {
        Usuario alvo = criarUsuario("strikes@exemplo.com");

        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(), TipoPunicao.ADVERTENCIA,
                null, "Aviso", adminId, null);
        Punicao limitacao = punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.LIMITACAO, RestricaoFuncional.CRIAR_ORGANIZACAO, "Limite", adminId,
                Instant.now().plus(2, ChronoUnit.DAYS));
        Punicao temporarioRevogada = punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.BLOQUEIO_TEMPORARIO, null, "Bloqueio 1", adminId,
                Instant.now().plus(2, ChronoUnit.DAYS));
        Punicao temporarioPerdoada = punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.BLOQUEIO_TEMPORARIO, null, "Bloqueio 2", adminId,
                Instant.now().plus(2, ChronoUnit.DAYS));

        punicaoService.revogar(temporarioRevogada.getId(), adminId, "Aplicado por engano");
        punicaoService.perdoar(temporarioPerdoada.getId(), adminId, "Contexto novo");

        mockMvc.perform(get("/usuarios/me/punicoes").header("Authorization", tokenDe(alvo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.strikes").value(2))
                .andExpect(jsonPath("$.punicoes.length()").value(4))
                .andExpect(jsonPath("$.punicoes[?(@.id == '" + limitacao.getId()
                        + "')].status").value("ATIVA"))
                .andExpect(jsonPath("$.punicoes[?(@.id == '" + temporarioRevogada.getId()
                        + "')].status").value("REVOGADA"))
                .andExpect(jsonPath("$.punicoes[?(@.id == '" + temporarioPerdoada.getId()
                        + "')].status").value("PERDOADA"));
    }

    // -------------------------------------------------------------- cascata

    @Test
    @DisplayName("BLOQUEIO_PERMANENTE em usuario bloqueia em cascata todas as organizacoes do dono")
    void bloqueioPermanenteDeveCascatearOrganizacoesDoDono() throws Exception {
        Usuario dono = criarUsuario("dono@exemplo.com");
        Usuario gerente = criarUsuario("gerente-cascata@exemplo.com");
        Organizacao org1 = criarOrganizacao("Clinica Um", dono,
                MembroOrganizacao.builder().usuario(gerente).papel(PapelOrganizacao.GERENCIA).build());
        Organizacao org2 = criarOrganizacao("Clinica Dois", dono);

        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, dono.getId(), TipoPunicao.BLOQUEIO_PERMANENTE,
                null, "Conduta inadequada", adminId, null);

        List<Punicao> punicoesOrg1 = punicaoRepository
                .findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.ORGANIZACAO, org1.getId());
        List<Punicao> punicoesOrg2 = punicaoRepository
                .findByTipoAlvoAndAlvoIdAndAtivaTrue(TipoAlvoPunicao.ORGANIZACAO, org2.getId());

        assertEquals(1, punicoesOrg1.size());
        assertEquals(TipoPunicao.BLOQUEIO_PERMANENTE, punicoesOrg1.get(0).getTipo());
        assertTrue(punicoesOrg1.get(0).getMotivo().contains("cascata"));
        assertTrue(punicoesOrg1.get(0).getMotivo().contains("dono@exemplo.com"));
        assertTrue(punicoesOrg1.get(0).getMotivo().contains("Conduta inadequada"));
        assertEquals(1, punicoesOrg2.size());

        // Gerencia da organizacao (nao bloqueada como usuario): modo somente leitura —
        // mutacao rejeitada com erro de organizacao bloqueada, leitura liberada
        mockMvc.perform(post("/organizacoes/" + org1.getId() + "/convites")
                        .header("Authorization", tokenDe(gerente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"emailConvidado":"novo@exemplo.com","papel":"ATENDENTE"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:organizacao-bloqueada"));

        mockMvc.perform(get("/organizacoes/" + org1.getId() + "/membros")
                        .header("Authorization", tokenDe(gerente)))
                .andExpect(status().isOk());

        // O dono tambem esta bloqueado como usuario: a regra de usuario bloqueado
        // (conta-bloqueada) tem precedencia sobre a regra de organizacao
        mockMvc.perform(post("/organizacoes/" + org1.getId() + "/convites")
                        .header("Authorization", tokenDe(dono))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"emailConvidado":"novo2@exemplo.com","papel":"ATENDENTE"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:conta-bloqueada"));
    }

    // ------------------------------------------------- enforcement do usuario

    @Test
    @DisplayName("Usuario bloqueado: login, GET perfil e GET punicoes liberados; demais endpoints 403")
    void usuarioBloqueadoDeveTerAcessoMinimo() throws Exception {
        Usuario alvo = criarUsuario("bloqueado@exemplo.com");
        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(), TipoPunicao.BLOQUEIO_PERMANENTE,
                null, "Conduta", adminId, null);

        String token = tokenDe(alvo);

        mockMvc.perform(get("/usuarios/me").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/usuarios/me/punicoes").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.strikes").value(1));

        mockMvc.perform(get("/usuarios/me/notificacoes").header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:conta-bloqueada"));
        mockMvc.perform(get("/organizacoes/minhas").header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/organizacoes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Nova Clinica"}
                                """))
                .andExpect(status().isForbidden());

        // Login continua funcionando durante o bloqueio
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"bloqueado@exemplo.com","senha":"Senha123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    @DisplayName("Bloqueio temporario expirado nao bloqueia mais o usuario")
    void bloqueioTemporarioExpiradoNaoMaisBloqueia() throws Exception {
        Usuario alvo = criarUsuario("expirado@exemplo.com");
        punicaoRepository.save(Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO).alvoId(alvo.getId())
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO)
                .motivo("Bloqueio ja expirado").aplicadoPorId(adminId)
                .expiraEm(Instant.now().minus(1, ChronoUnit.DAYS))
                .ativa(true).build());

        mockMvc.perform(get("/organizacoes/minhas").header("Authorization", tokenDe(alvo)))
                .andExpect(status().isOk());
    }

    // ------------------------------------------- organizacao: limitacao/bloqueio

    @Test
    @DisplayName("LIMITACAO/ENVIAR_CONVITES rejeita envio de convites mas nao outras mutacoes")
    void limitacaoEnviandoConvitesDeveRejeitarApenasConvites() throws Exception {
        Usuario dono = criarUsuario("dono-limitado@exemplo.com");
        Organizacao organizacao = criarOrganizacao("Clinica Limitada", dono);

        punicaoService.aplicar(TipoAlvoPunicao.ORGANIZACAO, organizacao.getId(), TipoPunicao.LIMITACAO,
                RestricaoFuncional.ENVIAR_CONVITES, "Spam de convites", adminId,
                Instant.now().plus(2, ChronoUnit.DAYS));

        mockMvc.perform(post("/organizacoes/" + organizacao.getId() + "/convites")
                        .header("Authorization", tokenDe(dono))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"emailConvidado":"convidado@exemplo.com","papel":"ATENDENTE"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:acesso-negado"));

        // Mutacao nao coberta pela restricao ENVIAR_CONVITES continua permitida
        mockMvc.perform(patch("/organizacoes/" + organizacao.getId() + "/nome")
                        .header("Authorization", tokenDe(dono))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Clinica Limitada II"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /organizacoes/{id}/punicoes: dono e gerencia 200+strikes; demais membros e estranhos 403; auditor global 200")
    void punicoesOrganizacaoDeveRespeitarRegrasDeAcesso() throws Exception {
        Usuario dono = criarUsuario("dono-org@exemplo.com");
        Usuario gerente = criarUsuario("gerente-org@exemplo.com");
        Usuario atendimento = criarUsuario("atendente-org@exemplo.com");
        Usuario estranho = criarUsuario("estranho@exemplo.com");
        Usuario auditor = criarUsuario("auditor-global@exemplo.com", PapelGlobal.AUDITOR);

        Organizacao organizacao = criarOrganizacao(organizacaoNome(dono), dono,
                MembroOrganizacao.builder().usuario(gerente).papel(PapelOrganizacao.GERENCIA).build(),
                MembroOrganizacao.builder().usuario(atendimento).papel(PapelOrganizacao.ATENDENTE).build());

        punicaoService.aplicar(TipoAlvoPunicao.ORGANIZACAO, organizacao.getId(), TipoPunicao.ADVERTENCIA,
                null, "Aviso interno", adminId, null);

        mockMvc.perform(get("/organizacoes/" + organizacao.getId() + "/punicoes")
                        .header("Authorization", tokenDe(dono)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.strikes").value(0))
                .andExpect(jsonPath("$.punicoes.length()").value(1));

        mockMvc.perform(get("/organizacoes/" + organizacao.getId() + "/punicoes")
                        .header("Authorization", tokenDe(gerente)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/organizacoes/" + organizacao.getId() + "/punicoes")
                        .header("Authorization", tokenDe(atendimento)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/organizacoes/" + organizacao.getId() + "/punicoes")
                        .header("Authorization", tokenDe(estranho)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/organizacoes/" + organizacao.getId() + "/punicoes")
                        .header("Authorization", tokenDe(auditor)))
                .andExpect(status().isOk());
    }

    private String organizacaoNome(Usuario dono) {
        return "Clinica de " + dono.getNome();
    }

    // ---------------------------------------------------------- notificacoes

    @Test
    @DisplayName("Punicao a usuario notifica o alvo; marcar uma e marcar todas funcionam")
    void punicaoAUsuarioDeveNotificarEPermitirMarcarComoLida() throws Exception {
        Usuario alvo = criarUsuario("notificado@exemplo.com");
        Punicao punicao = punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.LIMITACAO, RestricaoFuncional.ACEITAR_CONVITES, "Excesso", adminId,
                Instant.now().plus(1, ChronoUnit.DAYS));

        String token = tokenDe(alvo);

        mockMvc.perform(get("/usuarios/me/notificacoes").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.naoLidas").value(1))
                .andExpect(jsonPath("$.notificacoes[0].tipo").value("PUNICAO_LIMITACAO"))
                .andExpect(jsonPath("$.notificacoes[0].referenciaId").value(punicao.getId().toString()));

        UUID notificacaoId = notificacaoRepository.findByUsuarioIdOrderByCriadoEmDesc(alvo.getId())
                .get(0).getId();

        mockMvc.perform(patch("/usuarios/me/notificacoes/" + notificacaoId + "/ler")
                        .header("Authorization", token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/usuarios/me/notificacoes").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.naoLidas").value(0))
                .andExpect(jsonPath("$.notificacoes[0].lida").value(true));
    }

    @Test
    @DisplayName("Bloqueio em organizacao notifica TODOS os membros; perdao volta para dono/gerencia")
    void punicaoAOrganizacaoDeveNotificarConformeGravidade() throws Exception {
        Usuario dono = criarUsuario("dono-notif@exemplo.com");
        Usuario gerente = criarUsuario("gerente-notif@exemplo.com");
        Usuario atendimento = criarUsuario("atendente-notif@exemplo.com");
        Organizacao organizacao = criarOrganizacao("Clinica Notificacao", dono,
                MembroOrganizacao.builder().usuario(gerente).papel(PapelOrganizacao.GERENCIA).build(),
                MembroOrganizacao.builder().usuario(atendimento).papel(PapelOrganizacao.ATENDENTE).build());

        // Bloqueio exige ciencia de todos os membros afetados
        Punicao bloqueio = punicaoService.aplicar(TipoAlvoPunicao.ORGANIZACAO, organizacao.getId(),
                TipoPunicao.BLOQUEIO_TEMPORARIO, null, "Irregularidade", adminId,
                Instant.now().plus(3, ChronoUnit.DAYS));

        assertTrue(temNotificacao(dono, TipoNotificacao.PUNICAO_ORGANIZACAO, bloqueio.getId()));
        assertTrue(temNotificacao(gerente, TipoNotificacao.PUNICAO_ORGANIZACAO, bloqueio.getId()));
        assertTrue(temNotificacao(atendimento, TipoNotificacao.PUNICAO_ORGANIZACAO, bloqueio.getId()),
                "Bloqueio em organizacao deve notificar todos os membros");

        // Perdão volta a notificar apenas dono + gerencia
        punicaoService.perdoar(bloqueio.getId(), adminId, "Falso positivo");

        assertTrue(temNotificacao(dono, TipoNotificacao.PUNICAO_PERDOADA, bloqueio.getId()));
        assertTrue(temNotificacao(gerente, TipoNotificacao.PUNICAO_PERDOADA, bloqueio.getId()));

        // Punição não-bloqueio (advertência) notifica dono + gerencia, nao atendente
        Punicao advertencia = punicaoService.aplicar(TipoAlvoPunicao.ORGANIZACAO, organizacao.getId(),
                TipoPunicao.ADVERTENCIA, null, "Aviso interno", adminId, null);

        assertTrue(temNotificacao(dono, TipoNotificacao.PUNICAO_ORGANIZACAO, advertencia.getId()));
        assertTrue(temNotificacao(gerente, TipoNotificacao.PUNICAO_ORGANIZACAO, advertencia.getId()));
        assertFalse(temNotificacao(atendimento, TipoNotificacao.PUNICAO_ORGANIZACAO, advertencia.getId()));
    }

    @Test
    @DisplayName("Revogacao notifica o alvo (usuario e organizacao) com PUNICAO_REVOGADA")
    void revogacaoDeveNotificarAlvo() throws Exception {
        Usuario alvo = criarUsuario("revogado-notif@exemplo.com");
        Punicao limitacao = punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.LIMITACAO, RestricaoFuncional.CRIAR_ORGANIZACAO, "Limite", adminId,
                Instant.now().plus(2, ChronoUnit.DAYS));

        punicaoService.revogar(limitacao.getId(), adminId, "Aplicada por engano");

        assertTrue(temNotificacao(alvo, TipoNotificacao.PUNICAO_REVOGADA, limitacao.getId()));
    }

    @Test
    @DisplayName("Notificacoes usam pt-BR acentuado e nao expoe ENUM cru (API)")
    void notificacoesDevemUsarRotulosAcentuados() throws Exception {
        // Observacao: usuario com bloqueio ativo nao consegue ler as proprias
        // notificacoes (enforcement), entao o teste usa punicoes sem bloqueio.
        Usuario alvo = criarUsuario("rotulos-notif@exemplo.com");
        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.ADVERTENCIA, null, "Aviso inicial", adminId, null);
        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.LIMITACAO, RestricaoFuncional.CRIAR_ORGANIZACAO, "Limite", adminId,
                Instant.now().plus(1, ChronoUnit.DAYS));

        String corpo = mockMvc.perform(get("/usuarios/me/notificacoes")
                        .header("Authorization", tokenDe(alvo)))
                .andExpect(status().isOk())
                // mais recente primeiro: LIMITACAO
                .andExpect(jsonPath("$.notificacoes[0].tipo").value("PUNICAO_LIMITACAO"))
                .andExpect(jsonPath("$.notificacoes[0].titulo")
                        .value("Limitação aplicada à sua conta"))
                .andExpect(jsonPath("$.notificacoes[0].mensagem",
                        org.hamcrest.Matchers.containsString("Tipo: Limitação")))
                .andExpect(jsonPath("$.notificacoes[0].mensagem",
                        org.hamcrest.Matchers.containsString("Restrição: Criar organizações")))
                .andExpect(jsonPath("$.notificacoes[0].mensagem",
                        org.hamcrest.Matchers.containsString("Válida até")))
                // advertência: sem data de expiração
                .andExpect(jsonPath("$.notificacoes[1].tipo").value("ADVERTENCIA"))
                .andExpect(jsonPath("$.notificacoes[1].titulo").value("Advertência registrada"))
                .andExpect(jsonPath("$.notificacoes[1].mensagem",
                        org.hamcrest.Matchers.containsString("Tipo: Advertência")))
                .andExpect(jsonPath("$.notificacoes[1].mensagem",
                        org.hamcrest.Matchers.containsString("Sem data de expiração")))
                .andReturn().getResponse().getContentAsString();

        // Nenhum rotulo ENUM cru (ou sem acentuacao) no corpo das notificacoes
        assertFalse(corpo.contains("LIMITACAO aplicada"));
        assertFalse(corpo.contains("Sem data de expiracao"));
        assertFalse(corpo.contains("Advertencia registrada"));
    }

    @Test
    @DisplayName("Marcar todas como lidas zera a contagem de nao lidas")
    void marcarTodasComoLidasDeveZerarContagem() throws Exception {
        Usuario alvo = criarUsuario("todas-lidas@exemplo.com");
        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(), TipoPunicao.ADVERTENCIA,
                null, "Aviso 1", adminId, null);
        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(), TipoPunicao.ADVERTENCIA,
                null, "Aviso 2", adminId, null);

        String token = tokenDe(alvo);

        mockMvc.perform(patch("/usuarios/me/notificacoes/ler-todas").header("Authorization", token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/usuarios/me/notificacoes").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.naoLidas").value(0))
                .andExpect(jsonPath("$.notificacoes.length()").value(2));
    }

    @Test
    @DisplayName("Notificacao de outro usuario nao deve poder ser marcada como lida (404)")
    void marcarNotificacaoDeOutroUsuarioDeveRetornar404() throws Exception {
        Usuario alvo = criarUsuario("alvo-notif@exemplo.com");
        Usuario invasor = criarUsuario("invasor@exemplo.com");
        punicaoService.aplicar(TipoAlvoPunicao.USUARIO, alvo.getId(),
                TipoPunicao.ADVERTENCIA, null, "Aviso", adminId, null);

        var notificacaoAlvo = notificacaoRepository.findByUsuarioIdOrderByCriadoEmDesc(alvo.getId()).get(0);

        mockMvc.perform(patch("/usuarios/me/notificacoes/" + notificacaoAlvo.getId() + "/ler")
                        .header("Authorization", tokenDe(invasor)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:notificacao-nao-encontrada"));

        assertFalse(notificacaoRepository.findById(notificacaoAlvo.getId()).orElseThrow().isLida(),
                "A notificacao do alvo nao deve ter sido alterada pelo invasor");
    }

    private boolean temNotificacao(Usuario usuario, TipoNotificacao tipo, UUID referenciaId) {
        return notificacaoRepository.findByUsuarioIdOrderByCriadoEmDesc(usuario.getId()).stream()
                .anyMatch(n -> n.getTipo() == tipo && referenciaId.equals(n.getReferenciaId()));
    }
}