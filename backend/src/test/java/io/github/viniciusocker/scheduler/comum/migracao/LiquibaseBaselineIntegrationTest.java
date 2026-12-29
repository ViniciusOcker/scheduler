package io.github.viniciusocker.scheduler.comum.migracao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testes de integração/system do Liquibase no perfil {@code test}: o contexto é iniciado com o
 * H2 em memória vazio, o changelog baseline é aplicado do zero e o Hibernate roda com
 * {@code ddl-auto=validate}. A própria subida do contexto já prova que não há divergência
 * entidade × schema — qualquer mismatch faria a inicialização falhar antes dos testes.
 *
 * <p>Aqui verificamos de forma explícita: configuração dos perfis, criação das tabelas do
 * domínio, registro dos changesets em {@code DATABASECHANGELOG}, chaves estrangeiras, a
 * constraint unique de membresia e os índices declarados nas entidades.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class LiquibaseBaselineIntegrationTest {

    private static final List<String> TABELAS_DOMINIO = List.of(
            "usuarios",
            "usuario_papeis_globais",
            "organizacoes",
            "membros_organizacao",
            "convites_organizacao",
            "auditoria_organizacao",
            "punicoes",
            "notificacoes");

    @Autowired
    private Environment environment;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("ddl-auto deve ser validate: Liquibase é a única fonte de verdade do schema")
    void ddlAutoDeveEstarEmValidate() {
        assertEquals("validate", environment.getProperty("spring.jpa.hibernate.ddl-auto"));
    }

    @Test
    @DisplayName("spring.liquibase.change-log deve apontar para o changelog mestre")
    void changelogMestreDeveEstarConfigurado() {
        assertEquals("classpath:db/changelog/db.changelog-master.yaml",
                environment.getProperty("spring.liquibase.change-log"));
    }

    @Test
    @DisplayName("Baseline V1 deve criar todas as tabelas do domínio em banco vazio")
    void baselineDeveCriarTodasAsTabelas() {
        for (String tabela : TABELAS_DOMINIO) {
            Integer total = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE UPPER(table_name) = ?",
                    Integer.class, tabela.toUpperCase(Locale.ROOT));
            assertEquals(1, total, "Tabela esperada do baseline ausente: " + tabela);
        }
    }

    @Test
    @DisplayName("DATABASECHANGELOG deve registrar todos os changesets aplicados (V1 baseline + V2 perdao + V3 notificacoes)")
    void databaseChangelogDeveRegistrarChangesetsDoBaseline() {
        List<String> ids = jdbc.queryForList(
                "SELECT id FROM databasechangelog ORDER BY orderexecuted", String.class);

        assertEquals(9, ids.size(), "Espera-se o baseline V1 (7) + V2 perdao (1) + V3 notificacoes (1): " + ids);
        assertTrue(ids.contains("v1-0-0-create-usuarios"));
        assertTrue(ids.contains("v1-0-0-create-usuario-papeis-globais"));
        assertTrue(ids.contains("v1-0-0-create-organizacoes"));
        assertTrue(ids.contains("v1-0-0-create-membros-organizacao"));
        assertTrue(ids.contains("v1-0-0-create-convites-organizacao"));
        assertTrue(ids.contains("v1-0-0-create-auditoria-organizacao"));
        assertTrue(ids.contains("v1-0-0-create-punicoes"));
        assertTrue(ids.contains("v2-0-0-alter-punicoes-add-perdao"));
        assertTrue(ids.contains("v3-0-0-create-notificacoes"));
    }

    @Test
    @DisplayName("Schema deve conter as 8 FKs (incl. notificacoes->usuarios) e a unique uk_membro_org_usuario")
    void restricoesDevemEstarPresentes() {
        Integer foreignKeys = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_type = 'FOREIGN KEY'",
                Integer.class);
        assertEquals(8, foreignKeys,
                "FKs esperadas: papeis_globais->usuarios, organizacoes->usuarios, "
                        + "membros->organizacoes, membros->usuarios, convites->organizacoes, "
                        + "convites->usuarios, auditoria->organizacoes, notificacoes->usuarios");

        Integer unique = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.table_constraints "
                        + "WHERE constraint_name = 'UK_MEMBRO_ORG_USUARIO' AND constraint_type = 'UNIQUE'",
                Integer.class);
        assertEquals(1, unique);
    }

    @Test
    @DisplayName("Índices declarados nas @Table das entidades devem existir no schema")
    void indicesDevemEstarPresentes() {
        assertarIndice("usuarios", "idx_usuario_email");
        assertarIndice("usuarios", "idx_usuario_status_atividade");
        assertarIndice("organizacoes", "idx_org_status_atividade");
        assertarIndice("convites_organizacao", "idx_convite_email_status");
        assertarIndice("auditoria_organizacao", "idx_auditoria_org_data");
        assertarIndice("punicoes", "idx_punicao_alvo");
    }

    @Test
    @DisplayName("Tipos e nulabilidade de colunas representativas devem seguir as entidades")
    void colunasDevemTerTiposENulabilidadeCorretos() {
        // VARCHAR(255) NOT NULL — Usuario.senhaHash
        assertarColuna("usuarios", "senha_hash", "CHARACTER VARYING", 255, "NO");
        // TIMESTAMP WITH TIME ZONE NOT NULL — Instant mapeado pelo Hibernate
        assertarColuna("usuarios", "criado_em", "TIMESTAMP WITH TIME ZONE", null, "NO");
        // TIMESTAMP WITH TIME ZONE NULL — Instant opcional
        assertarColuna("usuarios", "excluido_em", "TIMESTAMP WITH TIME ZONE", null, "YES");
        // UUID NULL — referências polimórficas sem FK (AuditoriaOrganizacao.atorUsuarioId)
        assertarColuna("auditoria_organizacao", "ator_usuario_id", "UUID", null, "YES");
        // BOOLEAN NOT NULL — Punicao.ativa (primitive boolean)
        assertarColuna("punicoes", "ativa", "BOOLEAN", null, "NO");
        // V2 — perdao de punicao (campos opcionais)
        assertarColuna("punicoes", "perdoada_em", "TIMESTAMP WITH TIME ZONE", null, "YES");
        assertarColuna("punicoes", "perdoada_por_id", "UUID", null, "YES");
        assertarColuna("punicoes", "motivo_perdao", "CHARACTER VARYING", 500, "YES");
        // V3 — notificacoes
        assertarColuna("notificacoes", "usuario_id", "UUID", null, "NO");
        assertarColuna("notificacoes", "tipo", "CHARACTER VARYING", 30, "NO");
        assertarColuna("notificacoes", "titulo", "CHARACTER VARYING", 150, "NO");
        assertarColuna("notificacoes", "mensagem", "CHARACTER VARYING", 1000, "NO");
        assertarColuna("notificacoes", "lida", "BOOLEAN", null, "NO");
        assertarColuna("notificacoes", "lida_em", "TIMESTAMP WITH TIME ZONE", null, "YES");
    }

    private void assertarIndice(String tabela, String indice) {
        Integer total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.indexes WHERE table_name = ? AND index_name = ?",
                Integer.class, tabela.toUpperCase(Locale.ROOT), indice.toUpperCase(Locale.ROOT));
        assertEquals(1, total, "Índice ausente no schema: " + indice + " (" + tabela + ")");
    }

    private void assertarColuna(String tabela, String coluna, String tipoEsperado,
                                Integer comprimentoEsperado, String nulaEsperada) {
        // No H2 2.x, DATA_TYPE devolve o nome do tipo (ex.: CHARACTER VARYING, UUID);
        // DTD_IDENTIFIER é um ordinal opaco e não deve ser usado em asserções.
        var linha = jdbc.queryForMap(
                "SELECT data_type, character_maximum_length, is_nullable FROM information_schema.columns "
                        + "WHERE UPPER(table_name) = ? AND UPPER(column_name) = ?",
                tabela.toUpperCase(Locale.ROOT), coluna.toUpperCase(Locale.ROOT));
        assertEquals(tipoEsperado, String.valueOf(linha.get("DATA_TYPE")).toUpperCase(Locale.ROOT),
                "Tipo incorreto para " + tabela + "." + coluna);
        if (comprimentoEsperado != null) {
            assertEquals(comprimentoEsperado.longValue(), ((Number) linha.get("CHARACTER_MAXIMUM_LENGTH")).longValue(),
                    "Comprimento incorreto para " + tabela + "." + coluna);
        }
        assertEquals(nulaEsperada, String.valueOf(linha.get("IS_NULLABLE")).toUpperCase(Locale.ROOT),
                "Nulabilidade incorreta para " + tabela + "." + coluna);
    }
}