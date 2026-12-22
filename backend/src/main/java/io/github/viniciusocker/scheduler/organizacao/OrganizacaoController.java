package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos.*;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/organizacoes")
@RequiredArgsConstructor
public class OrganizacaoController {

    private final OrganizacaoService organizacaoService;

    @PostMapping
    public ResponseEntity<OrganizacaoResponse> criar(
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody CriarOrganizacaoRequest request) {
        Organizacao criada = organizacaoService.criar(usuario, request.nome());
        URI location = URI.create("/organizacoes/" + criada.getId());
        return ResponseEntity.created(location).body(OrganizacaoResponse.de(criada));
    }

    @GetMapping("/minhas")
    public ResponseEntity<List<MinhaOrganizacaoResponse>> listarMinhas(@AuthenticationPrincipal Usuario usuario) {
        List<MinhaOrganizacaoResponse> lista = organizacaoService.listarMinhasOrganizacoes(usuario).stream()
                .map(m -> MinhaOrganizacaoResponse.de(m, usuario.getId()))
                .toList();
        return ResponseEntity.ok(lista);
    }

    @PatchMapping("/{organizacaoId}/nome")
    public ResponseEntity<OrganizacaoResponse> alterarNome(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody AlterarNomeOrganizacaoRequest request) {
        Organizacao atualizada = organizacaoService.alterarNome(organizacaoId, usuario, request.nome());
        return ResponseEntity.ok(OrganizacaoResponse.de(atualizada));
    }

    @PostMapping("/{organizacaoId}/convites")
    public ResponseEntity<ConviteResponse> enviarConvite(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody EnviarConviteRequest request) {
        ConviteOrganizacao convite = organizacaoService.enviarConvite(
                organizacaoId, usuario, request.emailConvidado(), request.papel());
        URI location = URI.create("/convites/" + convite.getId());
        return ResponseEntity.created(location).body(ConviteResponse.de(convite));
    }

    @DeleteMapping("/{organizacaoId}/membros/me")
    public ResponseEntity<Void> sair(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario) {
        organizacaoService.sair(organizacaoId, usuario);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{organizacaoId}/transferir-posse")
    public ResponseEntity<OrganizacaoResponse> transferirPosse(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody TransferirPosseRequest request) {
        Organizacao atualizada = organizacaoService.transferirPosse(
                organizacaoId, usuario, request.novoDonoUsuarioId(), request.senhaAtual());
        return ResponseEntity.ok(OrganizacaoResponse.de(atualizada));
    }

    @DeleteMapping("/{organizacaoId}")
    public ResponseEntity<Void> excluir(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody ConfirmarSenhaRequest request) {
        organizacaoService.excluirLogicamente(organizacaoId, usuario, request.senhaAtual());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{organizacaoId}/auditoria")
    public ResponseEntity<List<AuditoriaResponse>> listarAuditoria(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario) {
        List<AuditoriaResponse> auditoria = organizacaoService.listarAuditoria(organizacaoId, usuario).stream()
                .map(AuditoriaResponse::de)
                .toList();
        return ResponseEntity.ok(auditoria);
    }
}