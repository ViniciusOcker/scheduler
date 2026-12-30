package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.comum.seguranca.JwtService;
import io.github.viniciusocker.scheduler.notificacao.NotificacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.ConviteOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.StatusOrganizacao;
import io.github.viniciusocker.scheduler.punicao.Punicao;
import io.github.viniciusocker.scheduler.punicao.PunicaoRepository;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.TipoPunicao;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integração do CheckSystem (três pilares) com o schema real (Liquibase + H2):
 * migrações em dia, detecção de anomalias de integridade semeadas, correção
 * com dry-run, manutenção manual de ciclo de vida e exposição do Prometheus.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CheckSystemIntegracaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private OrganizacaoRepository organizacaoRepository;

    @Autowired
    private PunicaoRepository punicaoRepository;

    @Autowired
    private MembroOrganizacaoRepository membroRepository;

    @Autowired
    private ConviteOrganizacaoRepository conviteRepository;

    @Autowired
    private AuditoriaOrganizacaoRepository auditoriaRepository;

    @Autowired
    private NotificacaoRepository notificacaoRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void limparBanco() {
        jdbcTemplate.update("SET REFERENTIAL_INTEGRITY TRUE");
        notificacaoRepository.deleteAll();
        punicaoRepository.deleteAll();
        auditoriaRepository.deleteAll();
        conviteRepository.deleteAll();
        membroRepository.deleteAll();
        organizacaoRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    private String tokenDe(Usuario usuario) {
        return "Bearer " + jwtService.gerarToken(usuario.getId(), usuario.getPapeisGlobais());
    }

    private Usuario criarUsuario(String email, Set<PapelGlobal> papeis) {
        return usuarioRepository.save(Usuario.builder()
                .nome("Usuario").sobrenome("Teste")
                .email(email)
                .senhaHash("{bcrypt}hash")
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(new HashSet<>(papeis))
                .build());
    }

    /** Semeia uma anomalia de cada tipo verificável e devolve o SYSADMIN. */
    private Usuario semearAnomalias() {
        Usuario sysadmin = criarUsuario("sysadmin@exemplo.com",
                Set.of(PapelGlobal.USUARIO, PapelGlobal.SYSADMIN));

        // 1. Usuário sem o papel base USUARIO (apenas OPERADOR)
        criarUsuario("sem Papel@exemplo.com".toLowerCase(), Set.of(PapelGlobal.OPERADOR));

        // 2. E-mail duplicado entre contas não excluídas
        criarUsuario("duplicado@exemplo.com", Set.of(PapelGlobal.USUARIO));
        criarUsuario("duplicado@exemplo.com", Set.of(PapelGlobal.USUARIO));

        // 3. Usuário EXCLUIDO além do prazo de purga (31 dias)
        Usuario excluido = criarUsuario("excluido@exemplo.com", Set.of(PapelGlobal.USUARIO));
        excluido.excluirLogicamente(Instant.now().minus(31, ChronoUnit.DAYS));
        usuarioRepository.save(excluido);

        // 4. Organização EXCLUIDA além do prazo de purga
        Organizacao orgExcluida = organizacaoRepository.save(Organizacao.builder()
                .nome("Clinica Antiga")
                .dono(sysadmin)
                .status(StatusOrganizacao.ATIVA)
                .build());
        orgExcluida.excluirLogicamente(Instant.now().minus(31, ChronoUnit.DAYS));
        organizacaoRepository.save(orgExcluida);

        // 5. Punição com expiração vencida e ativa = true
        punicaoRepository.save(Punicao.builder()
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(sysadmin.getId())
                .tipo(TipoPunicao.LIMITACAO)
                .motivo("Expirada mas ainda ativa")
                .aplicadoPorId(sysadmin.getId())
                .expiraEm(Instant.now().minus(1, ChronoUnit.DAYS))
                .ativa(true)
                .build());

        // 6/7/8. Órfãos (organização inexistente) — desativa temporariamente a
        // integridade referencial para simular registros órfãos de bugs/purga
        // parcial (em produção as FKs impedem criações normais).
        UUID orgFantasma = UUID.randomUUID();
        jdbcTemplate.update("SET REFERENTIAL_INTEGRITY FALSE");
        jdbcTemplate.update("""
                INSERT INTO membros_organizacao (id, organizacao_id, usuario_id, papel, criado_em)
                VALUES (?, ?, ?, 'ATENDENTE', CURRENT_TIMESTAMP)
                """, UUID.randomUUID(), orgFantasma, sysadmin.getId());
        jdbcTemplate.update("""
                INSERT INTO convites_organizacao
                    (id, organizacao_id, email_convidado, papel, convidado_por_id, status,
                     expira_em, criado_em, alterado_em)
                VALUES (?, ?, 'convidado@exemplo.com', 'ATENDENTE', ?, 'PENDENTE',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, UUID.randomUUID(), orgFantasma, sysadmin.getId());
        jdbcTemplate.update("""
                INSERT INTO auditoria_organizacao (id, organizacao_id, ator_usuario_id,
                        ator_nome_email, acao, detalhes, criado_em)
                VALUES (?, ?, ?, 'Sysadmin (sysadmin@exemplo.com)', 'ORGANIZACAO_CRIADA',
                        'org fantasma', CURRENT_TIMESTAMP)
                """, UUID.randomUUID(), orgFantasma, sysadmin.getId());
        jdbcTemplate.update("SET REFERENTIAL_INTEGRITY TRUE");

        return sysadmin;
    }

    @Test
    @DisplayName("GET /admin/sistema/check: migracoes em dia (Liquibase) + todas as anomalias de integridade detectadas")
    void checkDeveRetornarMigracoesEIntegridade() throws Exception {
        Usuario sysadmin = semearAnomalias();

        mockMvc.perform(get("/admin/sistema/check").header("Authorization", tokenDe(sysadmin)))
                .andExpect(status().isOk())
                // Pilar 1 — migracoes: Liquibase aplicado no startup do contexto de teste
                .andExpect(jsonPath("$.status").value("ALERTA"))
                .andExpect(jsonPath("$.migracoes.status").value("EM_DIA"))
                .andExpect(jsonPath("$.migracoes.totalChangesets").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.migracoes.bloqueado").value(false))
                .andExpect(jsonPath("$.migracoes.pendentes").isArray())
                .andExpect(jsonPath("$.migracoes.pendentes").isEmpty())
                // Pilar 2 — integridade: cada anomalia semeada deve aparecer
                .andExpect(jsonPath("$.integridade.status").value("ALERTA"))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'USUARIO_SEM_PAPEL_BASE')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'EMAIL_DUPLICADO')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'USUARIO_EXCLUIDO_ATEM_POZO')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'ORGANIZACAO_EXCLUIDA_ATEM_POZO')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'PUNICAO_EXPIRADA_ATIVA')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'MEMBRO_ORFAO')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'CONVITE_ORFAO')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'AUDITORIA_ORFA')].quantidade")
                        .value(1));
    }

    @Test
    @DisplayName("POST /integridade/corrigir: dry-run nao altera nada; correcao real repoe papel base e remove orphanos")
    void correcaoDeveRespeitarDryRunEAplicarApenasCorrecoesSeguras() throws Exception {
        Usuario sysadmin = semearAnomalias();
        String token = tokenDe(sysadmin);

        // Dry-run: diagnostica mas nao corrige
        mockMvc.perform(post("/admin/sistema/integridade/corrigir")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dryRun\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.depois").doesNotExist())
                .andExpect(jsonPath("$.correcoesAplicadas").isEmpty());

        mockMvc.perform(get("/admin/sistema/check").header("Authorization", token))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'USUARIO_SEM_PAPEL_BASE')].quantidade")
                        .value(1));

        // Correcao real: papel base reposto + orphanos removidos
        mockMvc.perform(post("/admin/sistema/integridade/corrigir")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dryRun\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(false))
                .andExpect(jsonPath("$.correcoesAplicadas.USUARIO_SEM_PAPEL_BASE").value(1))
                .andExpect(jsonPath("$.correcoesAplicadas.MEMBRO_ORFAO").value(1))
                .andExpect(jsonPath("$.correcoesAplicadas.CONVITE_ORFAO").value(1))
                .andExpect(jsonPath("$.depois.status").value("ALERTA"));

        mockMvc.perform(get("/admin/sistema/check").header("Authorization", token))
                // Corrigiveis resolvidos
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'USUARIO_SEM_PAPEL_BASE')]")
                        .doesNotExist())
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'MEMBRO_ORFAO')]")
                        .doesNotExist())
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'CONVITE_ORFAO')]")
                        .doesNotExist())
                // Informativos permanecem (exigem decisão de negócio / job de ciclo de vida)
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'EMAIL_DUPLICADO')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'PUNICAO_EXPIRADA_ATIVA')].quantidade")
                        .value(1))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'USUARIO_EXCLUIDO_ATEM_POZO')].quantidade")
                        .value(1));
    }

    @Test
    @DisplayName("POST /integridade/corrigir sem corpo faz dry-run por padrao (seguranca)")
    void correcaoSemCorpoDeveSerDryRun() throws Exception {
        Usuario sysadmin = semearAnomalias();

        mockMvc.perform(post("/admin/sistema/integridade/corrigir")
                        .header("Authorization", tokenDe(sysadmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.depois").doesNotExist());

        // Nada foi corrigido
        mockMvc.perform(get("/admin/sistema/check").header("Authorization", tokenDe(sysadmin)))
                .andExpect(jsonPath("$.integridade.anomalias[?(@.tipo == 'USUARIO_SEM_PAPEL_BASE')].quantidade")
                        .value(1));
    }

    @Test
    @DisplayName("Manutencao manual: purga usuarios/organicoes vencidos e retorna resumo; OPERADOR nao tem acesso")
    void manutencaoDeveExecutarCicloDeVida() throws Exception {
        Usuario sysadmin = semearAnomalias();

        mockMvc.perform(post("/admin/sistema/manutencao/usuarios")
                        .header("Authorization", tokenDe(sysadmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("USUARIOS"))
                .andExpect(jsonPath("$.resumo.purgados").value(1));

        mockMvc.perform(post("/admin/sistema/manutencao/organizacoes")
                        .header("Authorization", tokenDe(sysadmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("ORGANIZACOES"))
                .andExpect(jsonPath("$.resumo.purgadas").value(1));

        // O usuario e a organizacao EXCLUIDOS alem do prazo foram purgados
        assert usuarioRepository.findAll().stream()
                .noneMatch(u -> "excluido@exemplo.com".equals(u.getEmail()));
        assert organizacaoRepository.findAll().stream()
                .noneMatch(o -> "Clinica Antiga".equals(o.getNome()));

        // OPERADOR (sem SYSADMIN) nao executa manutencao
        Usuario operador = criarUsuario("operador@exemplo.com",
                Set.of(PapelGlobal.USUARIO, PapelGlobal.OPERADOR));
        mockMvc.perform(post("/admin/sistema/manutencao/usuarios")
                        .header("Authorization", tokenDe(operador)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/sistema/manutencao/organizacoes")
                        .header("Authorization", tokenDe(operador)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Actuator: health e Prometheus publicos (rede de observabilidade); demais endpoints exigem SYSADMIN")
    void actuatorDeveRespeitarFronteiraDeObservabilidade() throws Exception {
        Usuario sysadmin = semearAnomalias();

        // Health publico (probe de infraestrutura)
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        // Prometheus publico para o scraper interno; apos o check, as series
        // de dominio (migracoes + anomalias por tipo) ja esto publicadas
        mockMvc.perform(get("/admin/sistema/check").header("Authorization", tokenDe(sysadmin)))
                .andExpect(status().isOk());

        String corpo = mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String relevantes = corpo.lines()
                .filter(linha -> linha.contains("scheduler") || linha.contains("migracoes")
                        || linha.contains("integridade"))
                .reduce((a, b) -> a + "\n" + b).orElse("(nenhuma linha relevante)");
        String trecho = relevantes + " ||| INICIO: " + corpo.substring(0, Math.min(300, corpo.length()));
        org.junit.jupiter.api.Assertions.assertTrue(
                corpo.contains("scheduler_migracoes_aplicados"), "metricas ausentes no scrape: " + trecho);
        org.junit.jupiter.api.Assertions.assertTrue(
                corpo.contains("scheduler_integridade_contagem"), "metricas ausentes no scrape: " + trecho);
        org.junit.jupiter.api.Assertions.assertTrue(
                corpo.contains("scheduler_integridade_anomalias"), "metricas ausentes no scrape: " + trecho);
        org.junit.jupiter.api.Assertions.assertTrue(
                corpo.contains("EMAIL_DUPLICADO"), "metricas ausentes no scrape: " + trecho);

        // Demais endpoints do Actuator: negado sem autenticacao, liberado para SYSADMIN
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/metrics").header("Authorization", tokenDe(sysadmin)))
                .andExpect(status().isOk());
    }
}