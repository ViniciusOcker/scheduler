package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.MigracoesStatus;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.UltimoChangeset;
import liquibase.Liquibase;
import liquibase.changelog.ChangeSet;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pilar 1 do CheckSystem — Migrações e schema (Liquibase).
 *
 * <p>O schema é gerido exclusivamente pelo Liquibase (o Hibernate roda com
 * {@code ddl-auto: validate}), portanto a verificação lê a tabela de histórico
 * ({@code databasechangelog}) e a tabela de trava
 * ({@code databasechangeloglock}):</p>
 *
 * <ul>
 *   <li><b>total/último changeset</b> — contagem e último registro aplicado;</li>
 *   <li><b>bloqueio/falhas</b> — {@code LOCKED = true} indica execução
 *       interrompida (falha) com trava residual;</li>
 *   <li><b>pendentes</b> — diff defensivo via API do Liquibase (changesets do
 *       changelog ainda não aplicados); em caso de falha da API, a verificação
 *       degrada graciosamente (pendentes vazio + mensagem), sem quebrar o check;</li>
 *   <li><b>checksum</b> — {@code Liquibase.validate()} detecta checksum
 *       incompatível/drift entre o changelog e o banco.</li>
 * </ul>
 */
@Service
public class VerificacaoMigracoesService {

    private static final String QUERY_TOTAL = "SELECT COUNT(*) FROM databasechangelog";
    private static final String QUERY_APLICADOS = "SELECT id, author, filename FROM databasechangelog";
    private static final String QUERY_ULTIMO = """
            SELECT id, author, filename, dateexecuted, md5sum
            FROM databasechangelog
            ORDER BY dateexecuted DESC, orderexecuted DESC
            LIMIT 1
            """;
    private static final String QUERY_TRAVA = """
            SELECT locked, lockgranted, lockedby FROM databasechangeloglock
            """;

    private final JdbcTemplate jdbcTemplate;
    private final String caminhoChangeLog;
    private final String urlBanco;
    private final String usuarioBanco;
    private final String senhaBanco;
    private final String driverBanco;

    public VerificacaoMigracoesService(
            JdbcTemplate jdbcTemplate,
            @Value("${spring.liquibase.change-log:classpath:db/changelog/db.changelog-master.yaml}")
            String changeLogConfigurado,
            @Value("${spring.datasource.url:#{null}}") String urlBanco,
            @Value("${spring.datasource.username:}") String usuarioBanco,
            @Value("${spring.datasource.password:}") String senhaBanco,
            @Value("${spring.datasource.driver-class-name:}") String driverBanco) {
        this.jdbcTemplate = jdbcTemplate;
        this.caminhoChangeLog = changeLogConfigurado.replaceFirst("^classpath:", "");
        this.urlBanco = urlBanco;
        this.usuarioBanco = usuarioBanco;
        this.senhaBanco = senhaBanco;
        this.driverBanco = driverBanco;
    }

    public MigracoesStatus verificar() {
        long total = totalAplicados();
        UltimoChangeset ultimo = ultimoChangeset();
        TravaLock trava = travas();

        List<String> pendentes = List.of();
        String checksumMensagem = null;
        String observacaoApi = null;

        try {
            Set<String> aplicados = chavesAplicadas();
            pendentes = changesetsPendentes(aplicados);
            checksumMensagem = validarChecksum();
        } catch (Exception e) {
            // A verificação via API do Liquibase é um enriquecimento: se falhar
            // (driver/dialeto não suportado etc.), o pilar continua util com os
            // dados do histórico via SQL.
            observacaoApi = "verificacao de pendencias/checksum via Liquibase indisponivel: "
                    + resumir(e.getMessage());
        }

        String status;
        if (trava.bloqueado()) {
            status = "FALHAS";
        } else if (!pendentes.isEmpty() || checksumMensagem != null) {
            status = "ALERTA";
        } else {
            status = "EM_DIA";
        }

        String mensagem = montarMensagem(status, total, pendentes.size(), trava, checksumMensagem, observacaoApi);

        return new MigracoesStatus(status, total, ultimo, trava.bloqueado(), pendentes, checksumMensagem, mensagem);
    }

    private long totalAplicados() {
        Long total = jdbcTemplate.query(QUERY_TOTAL, rs -> rs.next() ? rs.getLong(1) : 0L);
        return total == null ? 0L : total;
    }

    private UltimoChangeset ultimoChangeset() {
        return jdbcTemplate.query(QUERY_ULTIMO, rs -> {
            if (!rs.next()) {
                return null;
            }
            Timestamp dataExecucao = rs.getTimestamp("dateexecuted");
            return new UltimoChangeset(
                    rs.getString("id"),
                    rs.getString("author"),
                    rs.getString("filename"),
                    dataExecucao == null ? null : dataExecucao.toInstant(),
                    rs.getString("md5sum")
            );
        });
    }

    private Set<String> chavesAplicadas() {
        Set<String> chaves = new HashSet<>();
        jdbcTemplate.query(QUERY_APLICADOS, rs -> {
            // chave id|autor (o arquivo pode variar de formato entre a API e o
            // histórico; id+autor identifica de forma estável o changeset)
            chaves.add(rs.getString("id") + "|" + rs.getString("author"));
        });
        return chaves;
    }

    private List<String> changesetsPendentes(Set<String> aplicados) throws Exception {
        // try-with-resources: Liquibase.close() libera a connection do banco
        // (evita vazamento com o refresh periódico de 5 minutos das métricas)
        try (Liquibase liquibase = novoLiquibase()) {
            List<ChangeSet> todos = liquibase.getDatabaseChangeLog().getChangeSets();
            return todos.stream()
                    .filter(changeset -> !aplicados.contains(changeset.getId() + "|" + changeset.getAuthor()))
                    .map(changeset -> changeset.getId() + "|" + changeset.getAuthor() + "|" + changeset.getFilePath())
                    .toList();
        }
    }

    /** {@code null} quando a validação passa; caso contrário, resumo do erro. */
    private String validarChecksum() throws Exception {
        try (Liquibase liquibase = novoLiquibase()) {
            liquibase.validate();
            return null;
        }
    }

    private Liquibase novoLiquibase() throws Exception {
        if (urlBanco == null || urlBanco.isBlank()) {
            throw new IllegalStateException("spring.datasource.url nao configurado");
        }
        Database database = DatabaseFactory.getInstance().openDatabase(
                urlBanco,
                usuarioBanco,
                senhaBanco,
                driverBanco.isBlank() ? null : driverBanco,
                null,
                null,
                null,
                new ClassLoaderResourceAccessor()
        );
        return new Liquibase(caminhoChangeLog, new ClassLoaderResourceAccessor(), database);
    }

    private TravaLock travas() {
        try {
            return jdbcTemplate.query(QUERY_TRAVA, rs -> {
                if (!rs.next()) {
                    return new TravaLock(false, null, null);
                }
                return new TravaLock(rs.getBoolean("locked"), rs.getString("lockgranted"), rs.getString("lockedby"));
            });
        } catch (Exception e) {
            // Tabela de trava ausente (cenário atípico): não bloqueia o check.
            return new TravaLock(false, null, null);
        }
    }

    private String montarMensagem(
            String status,
            long total,
            int pendentes,
            TravaLock trava,
            String checksumMensagem,
            String observacaoApi) {
        StringBuilder mensagem = new StringBuilder();
        switch (status) {
            case "FALHAS" -> mensagem.append("Execucao de migracao interrompida: trava ativa");
            case "ALERTA" -> mensagem.append("Migracoes requerem atencao");
            default -> mensagem.append("Migracoes em dia");
        }
        mensagem.append(" (").append(total).append(" changesets aplicados");
        if (pendentes > 0) {
            mensagem.append(", ").append(pendentes).append(" pendente(s)");
        }
        if (trava.bloqueado()) {
            mensagem.append(", travada por ").append(trava.lockedBy() == null ? "desconhecido" : trava.lockedBy());
        }
        if (checksumMensagem != null) {
            mensagem.append(", checksum incompativel");
        }
        mensagem.append(")");
        if (checksumMensagem != null) {
            mensagem.append(" — ").append(checksumMensagem);
        }
        if (observacaoApi != null) {
            mensagem.append(" — ").append(observacaoApi);
        }
        return mensagem.toString();
    }

    private static String resumir(String texto) {
        if (texto == null || texto.isBlank()) {
            return "sem detalhes";
        }
        String umaLinha = texto.replace('\n', ' ').trim();
        return umaLinha.length() > 200 ? umaLinha.substring(0, 200) + "..." : umaLinha;
    }

    private record TravaLock(boolean bloqueado, String lockGranted, String lockedBy) {
    }
}