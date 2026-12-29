package io.github.viniciusocker.scheduler.notificacao;

import io.github.viniciusocker.scheduler.notificacao.dto.NotificacaoDtos.MinhasNotificacoesResponse;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Endpoints self-service de notificacoes do usuario autenticado. O escopo e sempre
 * definido pelo principal da requisicao ({@code @AuthenticationPrincipal Usuario}),
 * portanto nenhum usuario consegue ler ou alterar notificacoes de outro.
 *
 * <p>Observacao: usuarios com bloqueio ativo ({@code BLOQUEIO_TEMPORARIO}/
 * {@code BLOQUEIO_PERMANENTE}) sao barrados pelo filtro de punicoes ativas neste
 * caminho — o acesso as notificacoes faz parte do bloqueio, conforme a regra de
 * enforcement de usuario bloqueado.</p>
 */
@RestController
@RequestMapping("/usuarios/me/notificacoes")
@RequiredArgsConstructor
public class NotificacaoController {

    private final NotificacaoService notificacaoService;

    @GetMapping
    public ResponseEntity<MinhasNotificacoesResponse> minhasNotificacoes(
            @AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(notificacaoService.listarMinhas(usuario.getId()));
    }

    @PatchMapping("/{notificacaoId}/ler")
    public ResponseEntity<Void> marcarComoLida(
            @AuthenticationPrincipal Usuario usuario,
            @PathVariable UUID notificacaoId) {
        notificacaoService.marcarComoLida(usuario.getId(), notificacaoId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/ler-todas")
    public ResponseEntity<Void> marcarTodasComoLidas(@AuthenticationPrincipal Usuario usuario) {
        notificacaoService.marcarTodasComoLidas(usuario.getId());
        return ResponseEntity.noContent().build();
    }
}