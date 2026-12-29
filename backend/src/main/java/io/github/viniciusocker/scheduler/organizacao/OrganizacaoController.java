package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.organizacao.dto.OrganizacaoDtos.*;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.HistoricoPunicoesResponse;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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

    /**
     * Historico de punicoes da organizacao + strikes. Acesso: dono/gerencia da
     * organizacao ou administradores globais (SYSADMIN/OPERADOR/AUDITOR), mesma regra
     * da auditoria. Punicoes ativas de LIMITACAO/BLOQUEIO_* tambem sao aplicadas pelo
     * filtro de punicoes ativas (mutacoes bloqueadas) e pelas validacoes de restricao
     * funcional do servico.
     */
    @GetMapping("/{organizacaoId}/punicoes")
    public ResponseEntity<HistoricoPunicoesResponse> listarPunicoes(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(organizacaoService.listarPunicoesOrganizacao(organizacaoId, usuario));
    }

    @GetMapping("/minhas")
    public ResponseEntity<Page<MinhaOrganizacaoResponse>> listarMinhas(
            @AuthenticationPrincipal Usuario usuario,
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) PapelOrganizacao papel,
            @PageableDefault(size = 20, sort = "organizacao.nome") Pageable pageable) {
        Page<MinhaOrganizacaoResponse> pagina = organizacaoService
                .listarMinhasOrganizacoes(usuario, nome, papel, pageable)
                .map(m -> MinhaOrganizacaoResponse.de(m, usuario.getId()));
        return ResponseEntity.ok(pagina);
    }

    @GetMapping("/{organizacaoId}")
    public ResponseEntity<OrganizacaoDetalheResponse> buscarDetalhes(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(organizacaoService.buscarDetalhes(organizacaoId, usuario));
    }

    @GetMapping("/{organizacaoId}/membros")
    public ResponseEntity<Page<MembroOrganizacaoResponse>> listarMembros(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario,
            @RequestParam(required = false) String termo,
            @RequestParam(required = false) PapelOrganizacao papel,
            @PageableDefault(size = 20, sort = "usuario.nome") Pageable pageable) {
        Page<MembroOrganizacaoResponse> pagina = organizacaoService
                .listarMembros(organizacaoId, usuario, termo, papel, pageable)
                .map(MembroOrganizacaoResponse::de);
        return ResponseEntity.ok(pagina);
    }

    @PatchMapping("/{organizacaoId}/membros/{usuarioId}/papel")
    public ResponseEntity<MembroOrganizacaoResponse> alterarPapelMembro(
            @PathVariable UUID organizacaoId,
            @PathVariable UUID usuarioId,
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody AlterarPapelMembroRequest request) {
        MembroOrganizacao atualizado = organizacaoService.alterarPapelMembro(
                organizacaoId, usuarioId, request.papel(), usuario);
        return ResponseEntity.ok(MembroOrganizacaoResponse.de(atualizado));
    }

    @DeleteMapping("/{organizacaoId}/membros/{usuarioId}")
    public ResponseEntity<Void> removerMembro(
            @PathVariable UUID organizacaoId,
            @PathVariable UUID usuarioId,
            @AuthenticationPrincipal Usuario usuario) {
        organizacaoService.removerMembro(organizacaoId, usuarioId, usuario);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{organizacaoId}/convites")
    public ResponseEntity<Page<ConviteResponse>> listarConvites(
            @PathVariable UUID organizacaoId,
            @AuthenticationPrincipal Usuario usuario,
            @RequestParam(required = false) StatusConvite status,
            @PageableDefault(size = 20, sort = "criadoEm") Pageable pageable) {
        Page<ConviteResponse> pagina = organizacaoService
                .listarConvitesDaOrganizacao(organizacaoId, usuario, status, pageable)
                .map(ConviteResponse::de);
        return ResponseEntity.ok(pagina);
    }

    @DeleteMapping("/{organizacaoId}/convites/{conviteId}")
    public ResponseEntity<Void> cancelarConvite(
            @PathVariable UUID organizacaoId,
            @PathVariable UUID conviteId,
            @AuthenticationPrincipal Usuario usuario) {
        organizacaoService.cancelarConvite(organizacaoId, conviteId, usuario);
        return ResponseEntity.noContent().build();
    }
}