package io.github.viniciusocker.scheduler.notificacao;

import io.github.viniciusocker.scheduler.notificacao.dto.NotificacaoDtos.MinhasNotificacoesResponse;
import io.github.viniciusocker.scheduler.notificacao.dto.NotificacaoDtos.NotificacaoResponse;
import io.github.viniciusocker.scheduler.notificacao.excecao.NotificacaoNaoEncontradaException;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacao;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.PapelOrganizacao;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Servico generico de notificacoes: persistencia, listagem com contagem de nao lidas
 * e marcacao de leitura, sempre com escopo pelo proprio usuario autenticado.
 *
 * <p>Punicoes a organizacoes notificam o dono ({@code Organizacao.dono}) e todos os
 * membros com papel {@link PapelOrganizacao#GERENCIA} (sem duplicatas quando o dono
 * tambem e membro GERENCIA).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificacaoService {

    private final NotificacaoRepository notificacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final OrganizacaoRepository organizacaoRepository;
    private final MembroOrganizacaoRepository membroRepository;

    @Transactional
    public void notificar(
            UUID destinatarioId,
            TipoNotificacao tipo,
            String titulo,
            String mensagem,
            UUID referenciaId) {

        Usuario destinatario = usuarioRepository.findById(destinatarioId)
                .orElseThrow(() -> new IllegalStateException(
                        "Destinatario de notificacao nao encontrado: " + destinatarioId));

        Notificacao salva = notificacaoRepository.save(Notificacao.builder()
                .usuario(destinatario)
                .tipo(tipo)
                .titulo(titulo)
                .mensagem(mensagem)
                .referenciaId(referenciaId)
                .build());

        log.info("[NOTIFICACAO] id={} tipo={} destinatario={} titulo={}",
                salva.getId(), tipo, destinatarioId, titulo);
    }

    /**
     * Notifica dono e membros GERENCIA de uma organizacao (emissao tipica de punicoes
     * ou perdooes aplicados a organizacao).
     */
    @Transactional
    public void notificarOrganizacao(
            UUID organizacaoId,
            TipoNotificacao tipo,
            String titulo,
            String mensagem,
            UUID referenciaId) {

        Organizacao organizacao = organizacaoRepository.findById(organizacaoId)
                .orElseThrow(() -> new IllegalStateException(
                        "Organizacao de notificacao nao encontrada: " + organizacaoId));

        Set<UUID> destinatarios = new LinkedHashSet<>();
        destinatarios.add(organizacao.getDono().getId());
        membroRepository.findByOrganizacaoId(organizacaoId).stream()
                .filter(membro -> membro.getPapel() == PapelOrganizacao.GERENCIA)
                .map(membro -> membro.getUsuario().getId())
                .forEach(destinatarios::add);

        destinatarios.forEach(destinatarioId ->
                notificar(destinatarioId, tipo, titulo, mensagem, referenciaId));
    }

    /**
     * Notifica TODOS os membros de uma organizacao (o dono esta incluido por ser
     * membro GERENCIA na criacao). Usada em eventos que afetam o conjunto
     * (renomeacao, exclusao) e em bloqueios de organizacao, que exigem Ciencia de
     * todos os afetados. {@code excetoUsuarioId} (opcional) evita notificar quem
     * praticou a acao.
     */
    @Transactional
    public void notificarTodosMembros(
            UUID organizacaoId,
            TipoNotificacao tipo,
            String titulo,
            String mensagem,
            UUID referenciaId,
            UUID excetoUsuarioId) {

        membroRepository.findByOrganizacaoId(organizacaoId).stream()
                .map(membro -> membro.getUsuario().getId())
                .filter(destinatarioId ->
                        excetoUsuarioId == null || !destinatarioId.equals(excetoUsuarioId))
                .distinct()
                .forEach(destinatarioId ->
                        notificar(destinatarioId, tipo, titulo, mensagem, referenciaId));
    }

    @Transactional(readOnly = true)
    public MinhasNotificacoesResponse listarMinhas(UUID usuarioId) {
        List<NotificacaoResponse> notificacoes = notificacaoRepository
                .findByUsuarioIdOrderByCriadoEmDesc(usuarioId).stream()
                .map(NotificacaoResponse::de)
                .toList();
        long naoLidas = notificacaoRepository.countByUsuarioIdAndLidaFalse(usuarioId);
        return new MinhasNotificacoesResponse(naoLidas, notificacoes);
    }

    /**
     * Marca uma notificacao como lida. O escopo e sempre o proprio usuario: tentar
     * marcar notificacao de outro usuario resulta em 404 (nao-divulgacao de existencia).
     */
    @Transactional
    public void marcarComoLida(UUID usuarioId, UUID notificacaoId) {
        Notificacao notificacao = notificacaoRepository.findByIdAndUsuarioId(notificacaoId, usuarioId)
                .orElseThrow(() -> new NotificacaoNaoEncontradaException("Notificacao nao encontrada."));
        notificacao.marcarComoLida();
        notificacaoRepository.save(notificacao);
    }

    @Transactional
    public void marcarTodasComoLidas(UUID usuarioId) {
        List<Notificacao> naoLidas = notificacaoRepository
                .findByUsuarioIdAndLidaFalseOrderByCriadoEmDesc(usuarioId);
        naoLidas.forEach(Notificacao::marcarComoLida);
        notificacaoRepository.saveAll(naoLidas);
        log.info("[NOTIFICACAO] {} notificacoes marcadas como lidas para o usuario {}",
                naoLidas.size(), usuarioId);
    }
}