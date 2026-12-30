package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoCicloVidaScheduler;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.ManutencaoCicloVidaResponse;
import io.github.viniciusocker.scheduler.usuario.UsuarioCicloVidaScheduler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pilar 3 do CheckSystem — Ações de manutenção (exclusivas a SYSADMIN,
 * garantidas pelo {@code SecurityConfig} em {@code /admin/sistema/**}).
 *
 * <p>Dispara manualmente os jobs de ciclo de vida
 * ({@link UsuarioCicloVidaScheduler} e {@link OrganizacaoCicloVidaScheduler})
 * retornando um resumo dos itens processados, e registra cada execução na
 * auditoria via log com o SYSADMIN responsável.</p>
 *
 * <p><b>Acoplamento de FK (nota de projeto):</b> a purga física de usuários
 * pode falhar com erro de constraint para usuários que ainda possuem
 * vínculos referenciados por FK ({@code membros_organizacao},
 * {@code convites_organizacao.convidado_por_id}, {@code organizacoes.dono_id}).
 * Hoje não existe fluxo de exclusão de usuários no produto (a lista de
 * purga é sempre vazia em produção); quando esse fluxo for criado, os
 * cascatas de vínculo devem ser tratados junto. A verificação de integridade
 * ({@code MEMBRO_ORFAO}) cobre o sintoma caso vínculos órfãos apareçam.</p>
 */
@Service
@RequiredArgsConstructor
public class ManutencaoService {

    private final UsuarioCicloVidaScheduler usuarioCicloVidaScheduler;
    private final OrganizacaoCicloVidaScheduler organizacaoCicloVidaScheduler;
    private final AuditoriaLogService auditoriaLog;

    /**
     * Executa os jobs de ciclo de vida de usuários (inativação por 180 dias de
     * inatividade + purga física de excluídos após a janela de 30 dias).
     */
    public ManutencaoCicloVidaResponse executarCicloVidaUsuarios(UUID sysadminId) {
        int inativados = usuarioCicloVidaScheduler.inativarContasSemAtividade();
        int purgados = usuarioCicloVidaScheduler.executarPurgaFisica();

        Map<String, Integer> resumo = new LinkedHashMap<>();
        resumo.put("inativados", inativados);
        resumo.put("purgados", purgados);

        auditoriaLog.registrar(new EventoAuditoria(
                EventosAuditoria.MANUTENCAO_CICLO_VIDA_USUARIOS,
                sysadminId,
                null,
                null,
                "Manutencao manual do ciclo de vida de usuarios: "
                        + inativados + " inativado(s), " + purgados + " purgado(s)"
        ));

        return new ManutencaoCicloVidaResponse(
                "USUARIOS", Instant.now(), inativados + purgados, resumo);
    }

    /**
     * Executa os jobs de ciclo de vida de organizações (exclusão lógica por
     * 180 dias de inatividade + purga física de excluídas após a janela de
     * 30 dias, incluindo membros, convites e auditoria associadas).
     */
    public ManutencaoCicloVidaResponse executarCicloVidaOrganizacoes(UUID sysadminId) {
        int excluidasLogicamente = organizacaoCicloVidaScheduler.excluirLogicamenteSemAtividade();
        int purgadas = organizacaoCicloVidaScheduler.executarPurgaFisica();

        Map<String, Integer> resumo = new LinkedHashMap<>();
        resumo.put("excluidasLogicamente", excluidasLogicamente);
        resumo.put("purgadas", purgadas);

        auditoriaLog.registrar(new EventoAuditoria(
                EventosAuditoria.MANUTENCAO_CICLO_VIDA_ORGANIZACOES,
                sysadminId,
                null,
                null,
                "Manutencao manual do ciclo de vida de organizacoes: "
                        + excluidasLogicamente + " excluida(s) logicamente, " + purgadas + " purgada(s)"
        ));

        return new ManutencaoCicloVidaResponse(
                "ORGANIZACOES", Instant.now(), excluidasLogicamente + purgadas, resumo);
    }
}