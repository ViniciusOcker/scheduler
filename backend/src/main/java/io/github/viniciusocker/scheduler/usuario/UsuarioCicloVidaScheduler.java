package io.github.viniciusocker.scheduler.usuario;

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

        paraExpurgo.forEach(usuario ->
                log.info("[USUARIO-PURGA-FISICA] id={} email={} excluidoEm={}",
                        usuario.getId(), usuario.getEmail(), usuario.getExcluidoEm())
        );

        usuarioRepository.deleteAll(paraExpurgo);
        return paraExpurgo.size();
    }
}