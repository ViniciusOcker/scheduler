package io.github.viniciusocker.scheduler.usuario;

import io.github.viniciusocker.scheduler.punicao.PunicaoService;
import io.github.viniciusocker.scheduler.punicao.TipoAlvoPunicao;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.HistoricoPunicoesResponse;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.PerfilUsuarioResponse;
import io.github.viniciusocker.scheduler.usuario.dto.AuthDtos.UsuarioResumoResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final PunicaoService punicaoService;

    @GetMapping("/me")
    public ResponseEntity<PerfilUsuarioResponse> meuPerfil(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(usuarioService.buscarPerfil(usuario));
    }

    /**
     * Autoedicao do perfil: apenas nome/sobrenome. O escopo e sempre definido
     * pelo principal da requisicao (PATCH /usuarios/me), portanto nenhum
     * usuario consegue editar o perfil de outro.
     */
    @PatchMapping("/me")
    public ResponseEntity<PerfilUsuarioResponse> atualizarMeuPerfil(
            @Valid @RequestBody AuthDtos.AtualizarMeuPerfilRequest request,
            @AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(usuarioService.atualizarMeuPerfil(usuario, request));
    }

    /**
     * Punicoes do proprio usuario autenticado (ativas e historicas) + contagem de
     * strikes (LIMITACAO/BLOQUEIO_* nao revogadas; perdoadas contam, advertencias e
     * revogadas nao). O escopo e sempre definido pelo principal da requisicao, portanto
     * nenhum usuario consegue consultar as punicoes de outro.
     */
    @GetMapping("/me/punicoes")
    public ResponseEntity<HistoricoPunicoesResponse> minhasPunicoes(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(HistoricoPunicoesResponse.de(
                punicaoService.contarStrikes(TipoAlvoPunicao.USUARIO, usuario.getId()),
                punicaoService.listarPunicoesDoUsuario(usuario.getId())));
    }

    @GetMapping("/buscar")
    public ResponseEntity<Page<UsuarioResumoResponse>> buscarPorTermo(
            @RequestParam(required = false) String termo,
            @PageableDefault(size = 10, sort = "nome") Pageable pageable) {
        return ResponseEntity.ok(usuarioService.buscarAtivosPorTermo(termo, pageable));
    }
}
