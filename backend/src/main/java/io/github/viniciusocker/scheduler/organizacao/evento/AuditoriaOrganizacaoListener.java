package io.github.viniciusocker.scheduler.organizacao.evento;

import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacao;
import io.github.viniciusocker.scheduler.organizacao.AuditoriaOrganizacaoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuditoriaOrganizacaoListener {

    private final AuditoriaOrganizacaoRepository auditoriaRepository;

    @EventListener
    public void aoOcorrerEvento(OrganizacaoEvento evento) {
        AuditoriaOrganizacao registro = AuditoriaOrganizacao.builder()
                .organizacao(evento.organizacao())
                .atorUsuarioId(evento.atorUsuarioId())
                .atorNomeEmail(evento.atorNomeEmail())
                .acao(evento.acao())
                .detalhes(evento.detalhes())
                .build();

        auditoriaRepository.save(registro);

        log.info("[AUDITORIA-ORG] orgId={} acao={} ator={} detalhes={}",
                evento.organizacao().getId(),
                evento.acao(),
                evento.atorNomeEmail(),
                evento.detalhes());
    }
}