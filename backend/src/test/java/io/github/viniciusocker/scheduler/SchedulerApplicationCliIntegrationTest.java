package io.github.viniciusocker.scheduler;

import io.github.viniciusocker.scheduler.comum.cli.CliAdminExecutor;
import io.github.viniciusocker.scheduler.notificacao.NotificacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.ConviteOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.punicao.PunicaoRepository;
import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.WebApplicationContext;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testes de integração da CLI administrativa: exercitam {@link CliAdminExecutor} contra JPA/H2
 * real e o fluxo completo de {@link SchedulerApplication#executarModoCli(String[])}, garantindo
 * que o modo CLI sobe o contexto sem servidor web ({@code WebApplicationType.NONE}).
 *
 * <p>O schema é criado pelo Liquibase (perfil {@code test}, H2 em memória nomeado e
 * compartilhado entre contextos via {@code DB_CLOSE_DELAY=-1}); os contextos CLI são
 * idempotentes quanto ao changelog (changesets já aplicados são ignorados) e o teste de banco
 * novo cobre a aplicação completa do baseline antes da promoção.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class SchedulerApplicationCliIntegrationTest {

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PunicaoRepository punicaoRepository;
    @Autowired
    private AuditoriaOrganizacaoRepository auditoriaRepository;
    @Autowired
    private ConviteOrganizacaoRepository conviteRepository;
    @Autowired
    private MembroOrganizacaoRepository membroRepository;
    @Autowired
    private OrganizacaoRepository organizacaoRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private CliAdminExecutor cliAdminExecutor;
    @Autowired
    private NotificacaoRepository notificacaoRepository;

    @BeforeEach
    void limparBase() {
        // Ordem inversa às dependências de chave estrangeira.
        notificacaoRepository.deleteAll();
        punicaoRepository.deleteAll();
        auditoriaRepository.deleteAll();
        conviteRepository.deleteAll();
        membroRepository.deleteAll();
        organizacaoRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    private void criarUsuario(String email, PapelGlobal... papeisExtras) {
        Set<PapelGlobal> papeis = new HashSet<>();
        papeis.add(PapelGlobal.USUARIO);
        papeis.addAll(Set.of(papeisExtras));
        usuarioRepository.save(Usuario.builder()
                .nome("Cli").sobrenome("Teste")
                .email(email)
                .senhaHash(passwordEncoder.encode("Senha123"))
                .status(StatusUsuario.ATIVO)
                .papeisGlobais(papeis)
                .build());
    }

    private Optional<Usuario> recarregar(String email) {
        return usuarioRepository.findByEmailAndStatusNot(email, StatusUsuario.EXCLUIDO);
    }

    // ------------------------------------------------- executor com JPA/H2 real

    @Test
    @DisplayName("promote-admin via CLI concede SYSADMIN ao usuario persistido")
    void promoverDeveConcederPapelNoBanco() {
        criarUsuario("cli@exemplo.com");

        int codigo = cliAdminExecutor.executar(new String[]{"--promote-admin=CLI@Exemplo.COM"});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
        assertTrue(recarregar("cli@exemplo.com").orElseThrow().isSysAdmin());
    }

    @Test
    @DisplayName("demote-admin via CLI revoga SYSADMIN preservando o papel base USUARIO")
    void demoverDeveRevogarPapelNoBanco() {
        criarUsuario("cli@exemplo.com", PapelGlobal.SYSADMIN);

        int codigo = cliAdminExecutor.executar(new String[]{"--demote-admin=cli@exemplo.com"});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
        Usuario usuario = recarregar("cli@exemplo.com").orElseThrow();
        assertFalse(usuario.possuiPapel(PapelGlobal.SYSADMIN));
        assertTrue(usuario.possuiPapel(PapelGlobal.USUARIO));
    }

    @Test
    @DisplayName("promover duas vezes deve ser idempotente no banco (papel único)")
    void promoverDeveSerIdempotenteNoBanco() {
        criarUsuario("cli@exemplo.com");

        assertEquals(CliAdminExecutor.SUCESSO,
                cliAdminExecutor.executar(new String[]{"--promote-admin=cli@exemplo.com"}));
        assertEquals(CliAdminExecutor.SUCESSO,
                cliAdminExecutor.executar(new String[]{"--promote-admin=cli@exemplo.com"}));

        long ocorrencias = recarregar("cli@exemplo.com").orElseThrow()
                .getPapeisGlobais().stream().filter(PapelGlobal.SYSADMIN::equals).count();
        assertEquals(1L, ocorrencias);
    }

    @Test
    @DisplayName("comando para usuario inexistente deve falhar com codigo 1 sem alterar o banco")
    void usuarioInexistenteDeveFalhar() {
        assertEquals(CliAdminExecutor.FALHA,
                cliAdminExecutor.executar(new String[]{"--promote-admin=nao.existe@exemplo.com"}));
        assertEquals(CliAdminExecutor.FALHA,
                cliAdminExecutor.executar(new String[]{"--demote-admin=nao.existe@exemplo.com"}));
        assertTrue(recarregar("nao.existe@exemplo.com").isEmpty());
    }

    @Test
    @DisplayName("usuario logicamente excluido nao deve ser alcancado pela CLI")
    void usuarioExcluidoNaoDeveSerAlcancado() {
        criarUsuario("excluido@exemplo.com");
        Usuario usuario = recarregar("excluido@exemplo.com").orElseThrow();
        usuario.excluirLogicamente(java.time.Instant.now());
        usuarioRepository.save(usuario);

        int codigo = cliAdminExecutor.executar(new String[]{"--promote-admin=excluido@exemplo.com"});

        assertEquals(CliAdminExecutor.FALHA, codigo);
    }

    // ------------------------------------------------ modo CLI completo (sem web)

    @Test
    @Timeout(value = 120, unit = TimeUnit.SECONDS)
    @DisplayName("executarModoCli deve promover usuario sem iniciar servidor web")
    void executarModoCliDevePromoverSemServidorWeb() {
        criarUsuario("modo-cli@exemplo.com");

        int codigo = SchedulerApplication.executarModoCli(
                new String[]{"--promote-admin=modo-cli@exemplo.com"});

        assertEquals(CliAdminExecutor.SUCESSO, codigo);
        assertTrue(recarregar("modo-cli@exemplo.com").orElseThrow().isSysAdmin());
    }

    @Test
    @Timeout(value = 120, unit = TimeUnit.SECONDS)
    @DisplayName("executarModoCli deve devolver codigo 1 para usuario inexistente")
    void executarModoCliDeveFalharParaUsuarioInexistente() {
        int codigo = SchedulerApplication.executarModoCli(
                new String[]{"--promote-admin=nao.existe@exemplo.com"});

        assertEquals(CliAdminExecutor.FALHA, codigo);
    }

    @Test
    @Timeout(value = 120, unit = TimeUnit.SECONDS)
    @DisplayName("contexto CLI deve ser contexto sem web (WebApplicationType.NONE) com beans da aplicacao")
    void contextoCliNaoDeveSerContextoWeb() {
        try (ConfigurableApplicationContext contexto =
                     SchedulerApplication.iniciarContextoCli(new String[]{})) {
            assertFalse(contexto instanceof WebApplicationContext,
                    "Modo CLI nao deve iniciar servidor web/servlet context");
            assertNotNull(contexto.getBean(CliAdminExecutor.class));
            assertNotNull(contexto.getBean(UsuarioRepository.class));
        }
    }

    @Test
    @Timeout(value = 120, unit = TimeUnit.SECONDS)
    @DisplayName("CLI em banco novo deve aplicar o baseline do Liquibase e promover sem servidor web")
    void cliEmBancoNovoDeveAplicarBaselineExecutarPromover() {
        String urlBancoNovo = "jdbc:h2:mem:scheduler_cli_novo_%s;DB_CLOSE_DELAY=-1;MODE=PostgreSQL"
                .formatted(UUID.randomUUID());

        try (ConfigurableApplicationContext contexto = SchedulerApplication.iniciarContextoCli(new String[]{
                "--spring.datasource.url=" + urlBancoNovo})) {
            assertFalse(contexto instanceof WebApplicationContext,
                    "Modo CLI nao deve iniciar servidor web/servlet context");

            JdbcTemplate jdbc = contexto.getBean(JdbcTemplate.class);
            Integer tabelasLiquibase = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE UPPER(table_name) = 'DATABASECHANGELOG'",
                    Integer.class);
            assertEquals(1, tabelasLiquibase, "Liquibase deve criar o historico em banco novo");
            Integer changesetsAplicados = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM databasechangelog WHERE id LIKE 'v1-%'", Integer.class);
            assertEquals(7, changesetsAplicados, "Baseline V1 deve ter 7 changesets aplicados");

            UsuarioRepository repositorio = contexto.getBean(UsuarioRepository.class);
            repositorio.save(Usuario.builder()
                    .nome("Novo").sobrenome("Admin")
                    .email("novo-banco@exemplo.com")
                    .senhaHash("hash")
                    .status(StatusUsuario.ATIVO)
                    .papeisGlobais(new HashSet<>(Set.of(PapelGlobal.USUARIO)))
                    .build());

            int codigo = contexto.getBean(CliAdminExecutor.class)
                    .executar(new String[]{"--promote-admin=novo-banco@exemplo.com"});

            assertEquals(CliAdminExecutor.SUCESSO, codigo);
            assertTrue(repositorio.findByEmailAndStatusNot("novo-banco@exemplo.com", StatusUsuario.EXCLUIDO)
                    .orElseThrow().isSysAdmin());
        }
    }
}