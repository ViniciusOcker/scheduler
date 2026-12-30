package io.github.viniciusocker.scheduler.usuario;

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
public class UsuarioCicloVidaScheduler {

    public static final int DIAS_INATIVIDADE = 180; // ~6 meses

    private final UsuarioRepository usuarioRepository;
    private final AuditoriaLogService auditoriaLog;

    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public int inativarContasSemAtividade() {
        Instant limite = Instant.now().minus(DIAS_INATIVIDADE, ChronoUnit.DAYS);
        List<Usuario> inativos = usuarioRepository.findByStatusAndUltimaAtividadeEmBefore(
                StatusUsuario.ATIVO, limite
        );

        inativos.forEach(usuario -> {
            usuario.marcarComoInativo();
            log.info("[USUARIO-INATIVADO] id={} email={} ultimaAtividadeEm={}",
                    usuario.getId(), usuario.getEmail(), usuario.getUltimaAtividadeEm());
            auditoriaLog.registrar(new EventoAuditoria(
                    EventosAuditoria.CICLO_VIDA_USUARIO_INATIVADO,
                    null,
                    usuario.getId(),
                    usuario.getEmail(),
                    "Conta inativada pelo ciclo de vida (180 dias sem atividade)"
            ));
        });

        usuarioRepository.saveAll(inativos);
        return inativos.size();
    }

    @Scheduled(cron = "0 30 2 * * *")
    @Transactional
    public int executarPurgaFisica() {
        Instant agora = Instant.now();
        List<Usuario> paraExpurgo = usuarioRepository.findByStatusAndExclusaoFisicaPrevistaParaBefore(
                StatusUsuario.EXCLUIDO, agora
        );

        paraExpurgo.forEach(usuario -> {
                log.info("[USUARIO-PURGA-FISICA] id={} email={} excluidoEm={}",
                        usuario.getId(), usuario.getEmail(), usuario.getExcluidoEm());
                auditoriaLog.registrar(new EventoAuditoria(
                        EventosAuditoria.CICLO_VIDA_USUARIO_PURGADO,
                        null,
                        usuario.getId(),
                        usuario.getEmail(),
                        "Conta excluida fisicamente pelo ciclo de vida (janela de 30 dias vencida)"
                ));
        });

        usuarioRepository.deleteAll(paraExpurgo);
        return paraExpurgo.size();
    }
}