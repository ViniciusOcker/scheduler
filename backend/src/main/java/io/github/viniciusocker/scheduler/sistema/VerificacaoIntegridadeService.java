package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.AnomaliaIntegridade;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeCorrecaoResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pilar 2 do CheckSystem — Integridade de dados.
 *
 * <p>Verificações leves (consultas agregadas/limitadas) que identificam
 * anomalias de domínio:</p>
 *
 * <ul>
 *   <li>{@code USUARIO_SEM_PAPEL_BASE} — usuário sem o papel base {@code USUARIO}
 *       (corrigível: o papel é reposto);</li>
 *   <li>{@code EMAIL_DUPLICADO} — e-mail duplicado entre contas não excluídas
 *       (informativo: a decisão de qual conta manter é de negócio);</li>
 *   <li>{@code USUARIO_EXCLUIDO_ATEM_POZO} / {@code ORGANIZACAO_EXCLUIDA_ATEM_POZO} —
 *       registros EXCLUIDOS que ultrapassaram a janela de 30 dias para purga
 *       física (informativo: a correção é o job de ciclo de vida —
 *       {@code ManutencaoService});</li>
 *   <li>{@code PUNICAO_EXPIRADA_ATIVA} — punição com {@code expira_em} vencida e
 *       {@code ativa = true} (informativo: em runtime a punição já não vigora —
 *       {@code Punicao.estaVigente} compara com a data — e finalizar a flag é
 *       domínio da revogação/perdão, que têm auditoria e notificação próprias);</li>
 *   <li>{@code MEMBRO_ORFAO} / {@code CONVITE_ORFAO} — associações apontando para
 *       organizações/usuários inexistentes (corrigíveis: remoção do órfão);</li>
 *   <li>{@code AUDITORIA_ORFA} — auditoria apontando para organização inexistente
 *       (informativo: auditoria é imutável por decisão de projeto).</li>
 * </ul>
 *
 * <p>A correção ({@link #corrigir(boolean)}) aceita <b>dry-run</b>: com
 * {@code dryRun = true} apenas diagnostica; com {@code false} aplica somente as
 * correções seguras ({@link TipoAnomaliaIntegridade#corrigivelAutomaticamente()}).</p>
 */
@Service
public class VerificacaoIntegridadeService {

    private static final int LIMITE_ALVOS = 50;

    private final JdbcTemplate jdbcTemplate;

    public VerificacaoIntegridadeService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public IntegridadeStatus verificar() {
        List<AnomaliaIntegridade> detectadas = new ArrayList<>();
        detectadas.add(usuariosSemPapelBase());
        detectadas.add(emailsDuplicados());
        detectadas.add(usuariosExcluidosAtemPozo());
        detectadas.add(organizacoesExcluidasAtemPozo());
        detectadas.add(punicoesExpiradasAtivas());
        detectadas.add(membrosOrfaos());
        detectadas.add(convitesOrfaos());
        detectadas.add(auditoriasOrfas());

        // Somente tipos COM anomalias entram na lista (tipos zerados ficam de
        // fora: a interface e as metricas tratam ausencia como zero)
        List<AnomaliaIntegridade> anomalias = detectadas.stream()
                .filter(anomalia -> anomalia.quantidade() > 0)
                .toList();

        long total = anomalias.stream().mapToLong(AnomaliaIntegridade::quantidade).sum();
        String status = total == 0 ? "OK" : "ALERTA";

        return new IntegridadeStatus(status, Instant.now(), total, anomalias);
    }

    /**
     * Verifica a integridade e aplica (ou não, conforme {@code dryRun}) as
     * correções seguras. No dry-run, {@code depois} é {@code null} e nenhuma
     * escrita acontece.
     */
    @Transactional
    public IntegridadeCorrecaoResponse corrigir(boolean dryRun) {
        IntegridadeStatus antes = verificar();

        Map<String, Long> correcoes = new LinkedHashMap<>();
        if (!dryRun) {
            correcoes.put(TipoAnomaliaIntegridade.USUARIO_SEM_PAPEL_BASE.name(), reporPapelBaseUsuarios());
            correcoes.put(TipoAnomaliaIntegridade.MEMBRO_ORFAO.name(), removerMembrosOrfaos());
            correcoes.put(TipoAnomaliaIntegridade.CONVITE_ORFAO.name(), removerConvitesOrfaos());
        }

        IntegridadeStatus depois = dryRun ? null : verificar();
        return new IntegridadeCorrecaoResponse(dryRun, Instant.now(), antes, correcoes, depois);
    }

    // ----------------------------------------------------------------- scans

    private AnomaliaIntegridade usuariosSemPapelBase() {
        List<String> alvos = jdbcTemplate.query(
                """
                SELECT u.id, u.email FROM usuarios u
                WHERE u.id NOT IN (
                    SELECT usuario_id FROM usuario_papeis_globais WHERE papel = 'USUARIO'
                )
                ORDER BY u.criado_em
                """,
                (rs, rowNum) -> rs.getString("id") + " (" + rs.getString("email") + ")"
        );
        return anomalia(TipoAnomaliaIntegridade.USUARIO_SEM_PAPEL_BASE, alvos);
    }

    private AnomaliaIntegridade emailsDuplicados() {
        List<String> alvos = jdbcTemplate.query(
                """
                SELECT email, COUNT(*) AS total FROM usuarios
                WHERE status <> 'EXCLUIDO'
                GROUP BY email HAVING COUNT(*) > 1
                ORDER BY email
                """,
                (rs, rowNum) -> rs.getString("email") + " (" + rs.getLong("total") + " contas)"
        );
        return anomalia(TipoAnomaliaIntegridade.EMAIL_DUPLICADO, alvos);
    }

    private AnomaliaIntegridade usuariosExcluidosAtemPozo() {
        List<String> alvos = jdbcTemplate.query(
                """
                SELECT id, email FROM usuarios
                WHERE status = 'EXCLUIDO'
                  AND exclusao_fisica_prevista_para IS NOT NULL
                  AND exclusao_fisica_prevista_para < CURRENT_TIMESTAMP
                ORDER BY exclusao_fisica_prevista_para
                """,
                (rs, rowNum) -> rs.getString("id") + " (" + rs.getString("email") + ")"
        );
        return anomalia(TipoAnomaliaIntegridade.USUARIO_EXCLUIDO_ATEM_POZO, alvos);
    }

    private AnomaliaIntegridade organizacoesExcluidasAtemPozo() {
        List<String> alvos = jdbcTemplate.query(
                """
                SELECT id, nome FROM organizacoes
                WHERE status = 'EXCLUIDA'
                  AND exclusao_fisica_prevista_para IS NOT NULL
                  AND exclusao_fisica_prevista_para < CURRENT_TIMESTAMP
                ORDER BY exclusao_fisica_prevista_para
                """,
                (rs, rowNum) -> rs.getString("id") + " (" + rs.getString("nome") + ")"
        );
        return anomalia(TipoAnomaliaIntegridade.ORGANIZACAO_EXCLUIDA_ATEM_POZO, alvos);
    }

    private AnomaliaIntegridade punicoesExpiradasAtivas() {
        List<String> alvos = jdbcTemplate.query(
                """
                SELECT id, tipo_alvo, alvo_id, expira_em FROM punicoes
                WHERE ativa = TRUE
                  AND expira_em IS NOT NULL
                  AND expira_em < CURRENT_TIMESTAMP
                ORDER BY expira_em
                """,
                (rs, rowNum) -> rs.getString("id") + " " + rs.getString("tipo_alvo")
                        + " alvo=" + rs.getString("alvo_id")
                        + " expirou em " + rs.getTimestamp("expira_em")
        );
        return anomalia(TipoAnomaliaIntegridade.PUNICAO_EXPIRADA_ATIVA, alvos);
    }

    private AnomaliaIntegridade membrosOrfaos() {
        List<String> alvos = jdbcTemplate.query(
                """
                SELECT m.id, m.organizacao_id, m.usuario_id FROM membros_organizacao m
                WHERE m.organizacao_id NOT IN (SELECT id FROM organizacoes)
                   OR m.usuario_id NOT IN (SELECT id FROM usuarios)
                ORDER BY m.criado_em
                """,
                (rs, rowNum) -> "membro=" + rs.getString("id")
                        + " org=" + rs.getString("organizacao_id")
                        + " usuario=" + rs.getString("usuario_id")
        );
        return anomalia(TipoAnomaliaIntegridade.MEMBRO_ORFAO, alvos);
    }

    private AnomaliaIntegridade convitesOrfaos() {
        List<String> alvos = jdbcTemplate.query(
                """
                SELECT c.id, c.organizacao_id, c.email_convidado FROM convites_organizacao c
                WHERE c.organizacao_id NOT IN (SELECT id FROM organizacoes)
                ORDER BY c.criado_em
                """,
                (rs, rowNum) -> "convite=" + rs.getString("id")
                        + " org=" + rs.getString("organizacao_id")
                        + " convidado=" + rs.getString("email_convidado")
        );
        return anomalia(TipoAnomaliaIntegridade.CONVITE_ORFAO, alvos);
    }

    private AnomaliaIntegridade auditoriasOrfas() {
        List<String> alvos = jdbcTemplate.query(
                """
                SELECT a.id, a.organizacao_id, a.acao FROM auditoria_organizacao a
                WHERE a.organizacao_id NOT IN (SELECT id FROM organizacoes)
                ORDER BY a.criado_em
                """,
                (rs, rowNum) -> "auditoria=" + rs.getString("id")
                        + " org=" + rs.getString("organizacao_id")
                        + " acao=" + rs.getString("acao")
        );
        return anomalia(TipoAnomaliaIntegridade.AUDITORIA_ORFA, alvos);
    }

    // --------------------------------------------------------------- correções

    /** Repõe o papel base {@code USUARIO} em usuários que o perderam. */
    private long reporPapelBaseUsuarios() {
        return jdbcTemplate.update(
                """
                INSERT INTO usuario_papeis_globais (usuario_id, papel)
                SELECT u.id, 'USUARIO' FROM usuarios u
                WHERE u.id NOT IN (
                    SELECT usuario_id FROM usuario_papeis_globais WHERE papel = 'USUARIO'
                )
                """
        );
    }

    private long removerMembrosOrfaos() {
        return jdbcTemplate.update(
                """
                DELETE FROM membros_organizacao
                WHERE organizacao_id NOT IN (SELECT id FROM organizacoes)
                   OR usuario_id NOT IN (SELECT id FROM usuarios)
                """
        );
    }

    private long removerConvitesOrfaos() {
        return jdbcTemplate.update(
                """
                DELETE FROM convites_organizacao
                WHERE organizacao_id NOT IN (SELECT id FROM organizacoes)
                """
        );
    }

    private AnomaliaIntegridade anomalia(TipoAnomaliaIntegridade tipo, List<String> alvos) {
        List<String> limitado = alvos.size() > LIMITE_ALVOS ? alvos.subList(0, LIMITE_ALVOS) : alvos;
        return new AnomaliaIntegridade(
                tipo.name(),
                tipo.descricao(),
                alvos.size(),
                List.copyOf(limitado)
        );
    }
}