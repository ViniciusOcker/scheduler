package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
import io.github.viniciusocker.scheduler.comum.auditoria.EventoAuditoria;
import io.github.viniciusocker.scheduler.comum.auditoria.EventosAuditoria;
import io.github.viniciusocker.scheduler.notificacao.NotificacaoService;
import io.github.viniciusocker.scheduler.notificacao.TipoNotificacao;
import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.StatusOrganizacao;
import io.github.viniciusocker.scheduler.punicao.excecao.AlvoPunidoException;
import io.github.viniciusocker.scheduler.punicao.excecao.PunicaoInvalidaException;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PunicaoService {

    public static final int LIMITE_STRIKES_PARA_PERMANENTE = 3;

    /**
     * Tipos que contabilizam strike: LIMITACAO, BLOQUEIO_TEMPORARIO e
     * BLOQUEIO_PERMANENTE, desde que NAO revogados (perdoados continuam contando).
     * Advertencias nunca contam. Ver {@link Punicao#contaComoStrike()}.
     */
    public static final List<TipoPunicao> TIPOS_STRIKE = List.of(
            TipoPunicao.LIMITACAO,
            TipoPunicao.BLOQUEIO_TEMPORARIO,
            TipoPunicao.BLOQUEIO_PERMANENTE
    );

    private static final int TAMANHO_MOTIVO = 500;
    private static final int TAMANHO_TITULO_NOTIFICACAO = 150;
    private static final int TAMANHO_MENSAGEM_NOTIFICACAO = 1000;

    private final PunicaoRepository punicaoRepository;
    private final OrganizacaoRepository organizacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoService notificacaoService;
    private final AuditoriaLogService auditoriaLog;

    @Transactional
    public Punicao aplicar(
            TipoAlvoPunicao tipoAlvo,
            UUID alvoId,
            TipoPunicao tipoSolicitado,
            RestricaoFuncional restricao,
            String motivo,
            UUID aplicadoPorId,
            Instant expiraEm) {

        if (motivo == null || motivo.isBlank()) {
            throw new PunicaoInvalidaException("O motivo da punicao e obrigatorio.");
        }

        Instant agora = Instant.now();
        TipoPunicao tipoEfetivo = tipoSolicitado;
        Instant expiracaoEfetiva = expiraEm;

        if (tipoSolicitado == TipoPunicao.LIMITACAO) {
            if (restricao == null) {
                throw new PunicaoInvalidaException("A restricao funcional e obrigatoria para punicao do tipo LIMITACAO.");
            }
            if (!RestricaoFuncional.ehValidaPara(restricao, tipoAlvo)) {
                throw new PunicaoInvalidaException(
                        "A restricao " + restricao + " nao e valida para o alvo " + tipoAlvo + "."
                );
            }
            validarExpiracaoFutura(expiraEm, agora);
        } else if (restricao != null) {
            throw new PunicaoInvalidaException("Restricao funcional so pode ser informada para punicao do tipo LIMITACAO.");
        }

        if (tipoSolicitado == TipoPunicao.BLOQUEIO_TEMPORARIO) {
            validarExpiracaoFutura(expiraEm, agora);
            long strikesAnteriores = punicaoRepository.countByTipoAlvoAndAlvoIdAndTipoIn(
                    tipoAlvo,
                    alvoId,
                    List.of(TipoPunicao.BLOQUEIO_TEMPORARIO, TipoPunicao.BLOQUEIO_PERMANENTE)
            );
            if (strikesAnteriores + 1 >= LIMITE_STRIKES_PARA_PERMANENTE) {
                tipoEfetivo = TipoPunicao.BLOQUEIO_PERMANENTE;
                expiracaoEfetiva = null;
                log.warn("[PUNICAO-3-STRIKES] Alvo {} ({}) atingiu {} strikes. Promovido para BLOQUEIO_PERMANENTE.",
                        tipoAlvo, alvoId, strikesAnteriores + 1);
            }
        } else if ((tipoSolicitado == TipoPunicao.ADVERTENCIA || tipoSolicitado == TipoPunicao.BLOQUEIO_PERMANENTE)
                && expiraEm != null) {
            throw new PunicaoInvalidaException("Punicoes do tipo " + tipoSolicitado + " nao aceitam data de expiracao.");
        }

        Punicao punicao = Punicao.builder()
                .tipoAlvo(tipoAlvo)
                .alvoId(alvoId)
                .tipo(tipoEfetivo)
                .restricao(restricao)
                .motivo(motivo.trim())
                .aplicadoPorId(aplicadoPorId)
                .expiraEm(expiracaoEfetiva)
                .build();

        Punicao salva = punicaoRepository.save(punicao);
        log.info("[PUNICAO-APLICADA] id={} alvo={}({}) tipo={} restricao={} admin={} motivo={}",
                salva.getId(), tipoAlvo, alvoId, tipoEfetivo, restricao, aplicadoPorId, salva.getMotivo());

        // Auditoria via log: ator/alvo identificados por UUID (o e-mail do
        // administrador seria um lookup adicional sem valor proporcional — a
        // responsabilização já está no actorUuid e nas notificações).
        auditoriaLog.registrar(new EventoAuditoria(
                EventosAuditoria.PUNICAO_APLICADA,
                aplicadoPorId,
                alvoId,
                null,
                "Punicao " + tipoEfetivo + " aplicada a " + tipoAlvo + " " + alvoId
                        + (restricao != null ? " (restricao " + restricao + ")" : "")
        ));

        notificarPunicao(salva);

        // Regra de cascata: bloqueio permanente em usuario dono bloqueia permanentemente
        // todas as organizacoes que ele possui (incluindo a promocao automatica de
        // BLOQUEIO_TEMPORARIO para PERMANENTE pelo limite de 3 strikes).
        if (tipoAlvo == TipoAlvoPunicao.USUARIO && tipoEfetivo == TipoPunicao.BLOQUEIO_PERMANENTE) {
            aplicarBloqueioPermanenteEmCascata(alvoId, aplicadoPorId, salva.getMotivo());
        }

        return salva;
    }

    @Transactional
    public Punicao revogar(UUID punicaoId, UUID adminId, String motivoRevogacao) {
        if (motivoRevogacao == null || motivoRevogacao.isBlank()) {
            throw new PunicaoInvalidaException("O motivo da revogacao e obrigatorio.");
        }

        Punicao punicao = buscarPunicao(punicaoId);

        if (punicao.getTipo() == TipoPunicao.ADVERTENCIA) {
            throw new PunicaoInvalidaException("Advertencias nao possuem revogacao.");
        }

        if (!punicao.isAtiva()) {
            throw new PunicaoInvalidaException("Esta punicao ja foi revogada ou perdoada.");
        }

        punicao.revogar(adminId, motivoRevogacao.trim());
        Punicao atualizada = punicaoRepository.save(punicao);
        log.info("[PUNICAO-REVOGADA] id={} alvo={}({}) admin={} motivo={}",
                atualizada.getId(), atualizada.getTipoAlvo(), atualizada.getAlvoId(), adminId, atualizada.getMotivoRevogacao());

        auditoriaLog.registrar(new EventoAuditoria(
                EventosAuditoria.PUNICAO_REVOGADA,
                adminId,
                atualizada.getAlvoId(),
                null,
                "Punicao " + atualizada.getId() + " revogada (alvo "
                        + atualizada.getTipoAlvo() + " " + atualizada.getAlvoId() + ")"
        ));

        notificarRevogacao(atualizada);
        return atualizada;
    }

    /**
     * Perdao: encerra o efeito ativo da punicao sem apaga-la como erro — a punicao
     * permanece no historico e continua contando como strike. Diferente da revogacao,
     * que invalida a punicao (ex.: aplicada por engano) e a exclui da contagem de strikes.
     * Nao ha notificacao de revogacao; o perdao notifica o alvo (usuario) ou o
     * dono/gerencia (organizacao).
     */
    @Transactional
    public Punicao perdoar(UUID punicaoId, UUID adminId, String motivoPerdao) {
        if (motivoPerdao == null || motivoPerdao.isBlank()) {
            throw new PunicaoInvalidaException("O motivo do perdao e obrigatorio.");
        }

        Punicao punicao = buscarPunicao(punicaoId);

        if (punicao.getTipo() == TipoPunicao.ADVERTENCIA) {
            throw new PunicaoInvalidaException("Advertencias nao possuem perdao.");
        }

        if (!punicao.isAtiva()) {
            throw new PunicaoInvalidaException("Esta punicao ja foi revogada ou perdoada.");
        }

        punicao.perdoar(adminId, motivoPerdao.trim());
        Punicao atualizada = punicaoRepository.save(punicao);
        log.info("[PUNICAO-PERDOADA] id={} alvo={}({}) admin={} motivo={}",
                atualizada.getId(), atualizada.getTipoAlvo(), atualizada.getAlvoId(), adminId, atualizada.getMotivoPerdao());

        auditoriaLog.registrar(new EventoAuditoria(
                EventosAuditoria.PUNICAO_PERDOADA,
                adminId,
                atualizada.getAlvoId(),
                null,
                "Punicao " + atualizada.getId() + " perdoada (alvo "
                        + atualizada.getTipoAlvo() + " " + atualizada.getAlvoId() + ")"
        ));

        notificarPerdao(atualizada);
        return atualizada;
    }

    /**
     * Contagem de strikes de um alvo (usuario ou organizacao): punicoes dos tipos
     * {@link #TIPOS_STRIKE} que nao foram revogadas.
     */
    @Transactional(readOnly = true)
    public long contarStrikes(TipoAlvoPunicao tipoAlvo, UUID alvoId) {
        return punicaoRepository.countStrikes(tipoAlvo, alvoId, TIPOS_STRIKE);
    }

    @Transactional(readOnly = true)
    public void validarPermissaoEscrita(TipoAlvoPunicao tipoAlvo, UUID alvoId) {
        Instant agora = Instant.now();
        List<Punicao> vigentes = punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(tipoAlvo, alvoId).stream()
                .filter(p -> p.estaVigente(agora))
                .toList();

        for (Punicao p : vigentes) {
            if (p.getTipo() == TipoPunicao.BLOQUEIO_PERMANENTE) {
                throw new AlvoPunidoException("Operacao bloqueada permanentemente por sancao administrativa. Motivo: " + p.getMotivo());
            }
            if (p.getTipo() == TipoPunicao.BLOQUEIO_TEMPORARIO) {
                throw new AlvoPunidoException("Conta/ConviteOrganizacaoRepository em modo somente leitura ate " + p.getExpiraEm() + ". Motivo: " + p.getMotivo());
            }
        }
    }

    @Transactional(readOnly = true)
    public void validarRestricao(TipoAlvoPunicao tipoAlvo, UUID alvoId, RestricaoFuncional restricaoAlvo) {
        validarPermissaoEscrita(tipoAlvo, alvoId);

        Instant agora = Instant.now();
        punicaoRepository.findByTipoAlvoAndAlvoIdAndAtivaTrue(tipoAlvo, alvoId).stream()
                .filter(p -> p.estaVigente(agora))
                .filter(p -> p.getTipo() == TipoPunicao.LIMITACAO && p.getRestricao() == restricaoAlvo)
                .findFirst()
                .ifPresent(p -> {
                    throw new AlvoPunidoException("Funcionalidade restrita (" + restricaoAlvo + ") ate " + p.getExpiraEm() + ". Motivo: " + p.getMotivo());
                });
    }

    @Transactional(readOnly = true)
    public List<Punicao> listarHistorico(TipoAlvoPunicao tipoAlvo, UUID alvoId) {
        return punicaoRepository.findByTipoAlvoAndAlvoIdOrderByCriadoEmDesc(tipoAlvo, alvoId);
    }

    /**
     * Historico completo (punicoes ativas, revogadas e expiradas) aplicadas a um
     * usuario. Base do endpoint self-service {@code GET /usuarios/me/punicoes},
     * sempre restrito ao proprio usuario autenticado.
     */
    @Transactional(readOnly = true)
    public List<Punicao> listarPunicoesDoUsuario(UUID usuarioId) {
        return listarHistorico(TipoAlvoPunicao.USUARIO, usuarioId);
    }

    private void validarExpiracaoFutura(Instant expiraEm, Instant agora) {
        if (expiraEm == null || !expiraEm.isAfter(agora)) {
            throw new PunicaoInvalidaException("A data de expiracao deve ser informada e estar no futuro.");
        }
    }

    private Punicao buscarPunicao(UUID punicaoId) {
        return punicaoRepository.findById(punicaoId)
                .orElseThrow(() -> new PunicaoInvalidaException("Punicao nao encontrada."));
    }

    /**
     * Cascata do bloqueio permanente: toda organizacao cujo {@code dono} seja o usuario
     * permanentemente bloqueado recebe BLOQUEIO_PERMANENTE com motivo referente ao
     * bloqueio do dono. Organizacoes excluidas sao ignoradas. A punicao em cascata e
     * notificada ao dono/gerencia como qualquer punicao de organizacao.
     */
    private void aplicarBloqueioPermanenteEmCascata(UUID donoId, UUID aplicadoPorId, String motivoOriginal) {
        List<Organizacao> organizacoes = organizacaoRepository.findByDonoIdAndStatusNot(donoId, StatusOrganizacao.EXCLUIDA);
        if (organizacoes.isEmpty()) {
            return;
        }

        String emailDono = usuarioRepository.findById(donoId)
                .map(usuario -> usuario.getEmail())
                .orElse(null);

        String referenciaDono = emailDono != null ? " (" + emailDono + ")" : "";
        for (Organizacao organizacao : organizacoes) {
            String motivoCascata = limitar(
                    "Bloqueio permanente em cascata: o dono da organizacao esta com bloqueio permanente"
                            + referenciaDono + ". Motivo original: " + motivoOriginal,
                    TAMANHO_MOTIVO);

            Punicao cascata = punicaoRepository.save(Punicao.builder()
                    .tipoAlvo(TipoAlvoPunicao.ORGANIZACAO)
                    .alvoId(organizacao.getId())
                    .tipo(TipoPunicao.BLOQUEIO_PERMANENTE)
                    .motivo(motivoCascata)
                    .aplicadoPorId(aplicadoPorId)
                    .build());

            log.info("[PUNICAO-CASCATA] BLOQUEIO_PERMANENTE aplicado a organizacao {} (dono bloqueado {})",
                    organizacao.getId(), donoId);

            // Reaproveita o e-mail do dono já carregado para a mensagem de
            // notificação (sem lookup adicional) no campo anonimizado.
            auditoriaLog.registrar(new EventoAuditoria(
                    EventosAuditoria.PUNICAO_APLICADA,
                    aplicadoPorId,
                    organizacao.getId(),
                    emailDono,
                    "Bloqueio permanente em cascata aplicado a organizacao " + organizacao.getId()
                            + " (dono bloqueado " + donoId + ")"
            ));

            notificarPunicaoOrganizacao(cascata, organizacao.getNome());
        }
    }

    private void notificarPunicao(Punicao punicao) {
        if (punicao.getTipoAlvo() == TipoAlvoPunicao.USUARIO) {
            usuarioRepository.findById(punicao.getAlvoId())
                    .ifPresent(usuario -> notificarPunicaoUsuario(punicao));
            return;
        }
        organizacaoRepository.findById(punicao.getAlvoId())
                .ifPresent(organizacao -> notificarPunicaoOrganizacao(punicao, organizacao.getNome()));
    }

    private void notificarPunicaoUsuario(Punicao punicao) {
        TipoNotificacao tipo = switch (punicao.getTipo()) {
            case ADVERTENCIA -> TipoNotificacao.ADVERTENCIA;
            case LIMITACAO -> TipoNotificacao.PUNICAO_LIMITACAO;
            case BLOQUEIO_TEMPORARIO, BLOQUEIO_PERMANENTE -> TipoNotificacao.PUNICAO_BLOQUEIO;
        };
        String titulo = switch (punicao.getTipo()) {
            case ADVERTENCIA -> "Advertência registrada";
            case LIMITACAO -> "Limitação aplicada à sua conta";
            case BLOQUEIO_TEMPORARIO -> "Bloqueio temporário aplicado à sua conta";
            case BLOQUEIO_PERMANENTE -> "Bloqueio permanente aplicado à sua conta";
        };
        notificacaoService.notificar(
                punicao.getAlvoId(), tipo, titulo, montarMensagemPunicao(punicao), punicao.getId());
    }

    private void notificarPunicaoOrganizacao(Punicao punicao, String nomeOrganizacao) {
        String titulo = limitar("Punição aplicada à organização " + nomeOrganizacao, TAMANHO_TITULO_NOTIFICACAO);
        String mensagem = montarMensagemPunicao(punicao);

        // Bloqueios exigem ciência de todos os membros afetados; demais punições
        // seguem para dono + gerencia.
        if (punicao.getTipo() == TipoPunicao.BLOQUEIO_TEMPORARIO
                || punicao.getTipo() == TipoPunicao.BLOQUEIO_PERMANENTE) {
            notificacaoService.notificarTodosMembros(
                    punicao.getAlvoId(), TipoNotificacao.PUNICAO_ORGANIZACAO,
                    titulo, mensagem, punicao.getId(), null);
            return;
        }

        notificacaoService.notificarOrganizacao(
                punicao.getAlvoId(), TipoNotificacao.PUNICAO_ORGANIZACAO, titulo,
                mensagem, punicao.getId());
    }

    private void notificarPerdao(Punicao punicao) {
        String mensagem = limitar(
                "A punição " + punicao.getTipo().rotulo() + " foi perdoada. Motivo: " + punicao.getMotivoPerdao(),
                TAMANHO_MENSAGEM_NOTIFICACAO);

        if (punicao.getTipoAlvo() == TipoAlvoPunicao.USUARIO) {
            usuarioRepository.findById(punicao.getAlvoId()).ifPresent(usuario ->
                    notificacaoService.notificar(
                            punicao.getAlvoId(), TipoNotificacao.PUNICAO_PERDOADA, "Punição perdoada",
                            mensagem, punicao.getId()));
            return;
        }

        organizacaoRepository.findById(punicao.getAlvoId()).ifPresent(organizacao ->
                notificacaoService.notificarOrganizacao(
                        punicao.getAlvoId(), TipoNotificacao.PUNICAO_PERDOADA,
                        "Punição perdoada na organização", mensagem, punicao.getId()));
    }

    private void notificarRevogacao(Punicao punicao) {
        String mensagem = limitar(
                "A punição " + punicao.getTipo().rotulo() + " foi revogada. Motivo: " + punicao.getMotivoRevogacao(),
                TAMANHO_MENSAGEM_NOTIFICACAO);

        if (punicao.getTipoAlvo() == TipoAlvoPunicao.USUARIO) {
            usuarioRepository.findById(punicao.getAlvoId()).ifPresent(usuario ->
                    notificacaoService.notificar(
                            punicao.getAlvoId(), TipoNotificacao.PUNICAO_REVOGADA, "Punição revogada",
                            mensagem, punicao.getId()));
            return;
        }

        organizacaoRepository.findById(punicao.getAlvoId()).ifPresent(organizacao ->
                notificacaoService.notificarOrganizacao(
                        punicao.getAlvoId(), TipoNotificacao.PUNICAO_REVOGADA,
                        "Punição revogada na organização", mensagem, punicao.getId()));
    }

    private String montarMensagemPunicao(Punicao punicao) {
        StringBuilder mensagem = new StringBuilder("Tipo: ").append(punicao.getTipo().rotulo());
        if (punicao.getRestricao() != null) {
            mensagem.append(". Restrição: ").append(punicao.getRestricao().rotulo());
        }
        mensagem.append(". Motivo: ").append(punicao.getMotivo());
        mensagem.append(punicao.getExpiraEm() != null
                ? ". Válida até: " + punicao.getExpiraEm()
                : ". Sem data de expiração.");
        return limitar(mensagem.toString(), TAMANHO_MENSAGEM_NOTIFICACAO);
    }

    private String limitar(String texto, int tamanhoMaximo) {
        return texto.length() <= tamanhoMaximo ? texto : texto.substring(0, tamanhoMaximo);
    }
}