package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.IntegridadeCorrecaoResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.ManutencaoCicloVidaResponse;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de administração de sistema. O acesso exclusivo a SYSADMIN é
 * garantido pelo {@code SecurityConfig} em {@code /admin/sistema/**}.
 *
 * <p>Pilares do CheckSystem: migrações/schema e integridade de dados
 * ({@code GET /check}), correção de integridade com dry-run
 * ({@code POST /integridade/corrigir}) e ações de manutenção — jobs de ciclo
 * de vida ({@code POST /manutencao/*}). Todas as ações de manutenção e
 * correção são registradas na auditoria via log.</p>
 */
@RestController
@RequestMapping("/admin/sistema")
@RequiredArgsConstructor
public class AdminSistemaController {

    private final CheckSystemService checkSystemService;
    private final VerificacaoIntegridadeService verificacaoIntegridade;
    private final ManutencaoService manutencaoService;
    private final AuditoriaLogService auditoriaLog;

    /**
     * Verificação completa (migrações + integridade + estatísticas). Somente
     * leitura — para aplicar correções de integridade use
     * {@code POST /integridade/corrigir}.
     */
    @GetMapping("/check")
    public ResponseEntity<CheckSystemResponse> checkSystem() {
        return ResponseEntity.ok(checkSystemService.verificar());
    }

    /**
     * Verifica a integridade e aplica as correções seguras. Com
     * {@code {"dryRun": true}} (ou corpo ausente) apenas diagnostica — nenhuma
     * escrita é feita.
     */
    @PostMapping("/integridade/corrigir")
    public ResponseEntity<IntegridadeCorrecaoResponse> corrigirIntegridade(
            @RequestBody(required = false) CorrigirIntegridadeRequest request,
            @AuthenticationPrincipal Usuario sysadmin) {
        boolean dryRun = request == null || request.dryRun() == null || request.dryRun();
        IntegridadeCorrecaoResponse resposta = verificacaoIntegridade.corrigir(dryRun);

        if (dryRun) {
            auditoriaLog.registrar(new EventoAuditoria(
                    EventosAuditoria.INTEGRIDADE_VERIFICADA,
                    sysadmin != null ? sysadmin.getId() : null,
                    null,
                    null,
                    "Verificacao de integridade (dry-run): "
                            + resposta.antes().totalAnomalias() + " anomalia(s)"
            ));
        } else {
            auditoriaLog.registrar(new EventoAuditoria(
                    EventosAuditoria.INTEGRIDADE_CORRECOES_APLICADAS,
                    sysadmin != null ? sysadmin.getId() : null,
                    null,
                    null,
                    "Correcoes de integridade aplicadas: " + resposta.correcoesAplicadas()
            ));
        }

        return ResponseEntity.ok(resposta);
    }

    /** Executa manualmente os jobs de ciclo de vida de usuários (SYSADMIN). */
    @PostMapping("/manutencao/usuarios")
    public ResponseEntity<ManutencaoCicloVidaResponse> manutencaoUsuarios(
            @AuthenticationPrincipal Usuario sysadmin) {
        return ResponseEntity.ok(
                manutencaoService.executarCicloVidaUsuarios(sysadmin != null ? sysadmin.getId() : null)
        );
    }

    /** Executa manualmente os jobs de ciclo de vida de organizações (SYSADMIN). */
    @PostMapping("/manutencao/organizacoes")
    public ResponseEntity<ManutencaoCicloVidaResponse> manutencaoOrganizacoes(
            @AuthenticationPrincipal Usuario sysadmin) {
        return ResponseEntity.ok(
                manutencaoService.executarCicloVidaOrganizacoes(sysadmin != null ? sysadmin.getId() : null)
        );
    }

    /** Corpo opcional de {@code POST /integridade/corrigir}; padrão dry-run. */
    public record CorrigirIntegridadeRequest(Boolean dryRun) {
    }
}