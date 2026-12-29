package io.github.viniciusocker.scheduler.organizacao;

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
        }

        return paraExpurgo.size();
    }
}