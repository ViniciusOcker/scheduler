package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.punicao.excecao.AlvoPunidoException;
import io.github.viniciusocker.scheduler.punicao.excecao.PunicaoInvalidaException;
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

    private final PunicaoRepository punicaoRepository;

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
        return salva;
    }

    @Transactional
    public Punicao revogar(UUID punicaoId, UUID adminId, String motivoRevogacao) {
        if (motivoRevogacao == null || motivoRevogacao.isBlank()) {
            throw new PunicaoInvalidaException("O motivo da revogacao e obrigatorio.");
        }

        Punicao punicao = punicaoRepository.findById(punicaoId)
                .orElseThrow(() -> new PunicaoInvalidaException("Punicao nao encontrada."));

        if (!punicao.isAtiva()) {
            throw new PunicaoInvalidaException("Esta punicao ja foi revogada.");
        }

        punicao.revogar(adminId, motivoRevogacao.trim());
        Punicao atualizada = punicaoRepository.save(punicao);
        log.info("[PUNICAO-REVOGADA] id={} alvo={}({}) admin={} motivo={}",
                atualizada.getId(), atualizada.getTipoAlvo(), atualizada.getAlvoId(), adminId, atualizada.getMotivoRevogacao());
        return atualizada;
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
}