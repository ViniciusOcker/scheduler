package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrganizacaoCicloVidaScheduler {

    public static final int DIAS_INATIVIDADE = 180; // ~6 meses

    private final OrganizacaoRepository organizacaoRepository;
    private final MembroOrganizacaoRepository membroRepository;
    private final ConviteOrganizacaoRepository conviteRepository;
    private final AuditoriaOrganizacaoRepository auditoriaRepository;
    private final AuditoriaLogService auditoriaLog;

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public int excluirLogicamenteSemAtividade() {
        Instant agora = Instant.now();
        Instant limite = agora.minus(DIAS_INATIVIDADE, ChronoUnit.DAYS);
        List<Organizacao> inativas = organizacaoRepository.findByStatusAndUltimaAtividadeEmBefore(
                StatusOrganizacao.ATIVA, limite
        );

        inativas.forEach(org -> {
            org.excluirLogicamente(agora);
            log.info("[ORG-INATIVIDADE-EXCLUSAO-LOGICA] id={} nome={} ultimaAtividadeEm={} purgaPrevista={}",
                    org.getId(), org.getNome(), org.getUltimaAtividadeEm(), org.getExclusaoFisicaPrevistaPara());
            auditoriaLog.registrar(new EventoAuditoria(
                    EventosAuditoria.CICLO_VIDA_ORGANIZACAO_EXCLUIDA_LOGICAMENTE,
                    null,
                    org.getId(),
                    null,
                    "Organizacao excluida logicamente pelo ciclo de vida (180 dias sem atividade)"
            ));
        });

        organizacaoRepository.saveAll(inativas);
        return inativas.size();
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public int executarPurgaFisica() {
        Instant agora = Instant.now();
        List<Organizacao> paraExpurgo = organizacaoRepository.findByStatusAndExclusaoFisicaPrevistaParaBefore(
                StatusOrganizacao.EXCLUIDA, agora
        );

        for (Organizacao org : paraExpurgo) {
            auditoriaRepository.deleteByOrganizacaoId(org.getId());
            conviteRepository.deleteByOrganizacaoId(org.getId());
            membroRepository.deleteByOrganizacaoId(org.getId());
            organizacaoRepository.delete(org);

            log.info("[ORG-PURGA-FISICA] id={} nome={} excluidaEm={}",
                    org.getId(), org.getNome(), org.getExcluidaEm());
            auditoriaLog.registrar(new EventoAuditoria(
                    EventosAuditoria.CICLO_VIDA_ORGANIZACAO_PURGADA,
                    null,
                    org.getId(),
                    null,
                    "Organizacao excluida fisicamente pelo ciclo de vida (janela de 30 dias vencida)"
            ));
        }

        return paraExpurgo.size();
    }
}