package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.organizacao.excecao.PermissaoOrganizacaoNegadaException;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.AplicarPunicaoRequest;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.PunicaoResponse;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.RevogarPunicaoRequest;
import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminPunicaoControllerTest {

    @Mock
    private PunicaoService punicaoService;

    @InjectMocks
    private AdminPunicaoController controller;

    private Usuario usuarioComPapel(PapelGlobal papel) {
        return Usuario.builder()
                .id(UUID.randomUUID())
                .papeisGlobais(Set.of(papel))
                .build();
    }

    @Test
    @DisplayName("Deve aplicar punicao quando usuario for OPERADOR ou SYSADMIN")
    void deveAplicarPunicao() {
        Usuario operador = usuarioComPapel(PapelGlobal.OPERADOR);
        UUID alvoId = UUID.randomUUID();
        var req = new AplicarPunicaoRequest(
                TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA,
                RestricaoFuncional.ENVIAR_CONVITES, "Motivo", null
        );
        Punicao punicao = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(alvoId)
                .tipo(TipoPunicao.ADVERTENCIA)
                .restricao(RestricaoFuncional.ENVIAR_CONVITES)
                .motivo("Motivo")
                .aplicadoPorId(operador.getId())
                .criadoEm(Instant.now())
                .build();

        when(punicaoService.aplicar(any(), any(), any(), any(), any(), any(), any())).thenReturn(punicao);

        ResponseEntity<PunicaoResponse> res = controller.aplicar(operador, req);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals(punicao.getId(), res.getBody().id());
    }

    @Test
    @DisplayName("Deve revogar punicao quando usuario for SYSADMIN")
    void deveRevogarPunicao() {
        Usuario sysadmin = usuarioComPapel(PapelGlobal.SYSADMIN);
        UUID punicaoId = UUID.randomUUID();
        var req = new RevogarPunicaoRequest("Revogado apos revisao");
        Punicao revogada = Punicao.builder()
                .id(punicaoId)
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(sysadmin.getId())
                .criadoEm(Instant.now())
                .revogadaEm(Instant.now())
                .build();

        when(punicaoService.revogar(punicaoId, sysadmin.getId(), req.motivoRevogacao())).thenReturn(revogada);

        ResponseEntity<PunicaoResponse> res = controller.revogar(punicaoId, sysadmin, req);
        assertEquals(HttpStatus.OK, res.getStatusCode());
    }

    @Test
    @DisplayName("Deve permitir que AUDITOR liste historico, mas impedir aplicar/revogar")
    void deveValidarPermissoesAuditorEComum() {
        Usuario auditor = usuarioComPapel(PapelGlobal.AUDITOR);
        Usuario comum = usuarioComPapel(PapelGlobal.USUARIO);
        UUID alvoId = UUID.randomUUID();

        when(punicaoService.listarHistorico(TipoAlvoPunicao.USUARIO, alvoId)).thenReturn(List.of());

        assertEquals(HttpStatus.OK, controller.listarHistorico(auditor, TipoAlvoPunicao.USUARIO, alvoId).getStatusCode());
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> controller.listarHistorico(comum, TipoAlvoPunicao.USUARIO, alvoId));
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> controller.aplicar(auditor, new AplicarPunicaoRequest(
                        TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA,
                        RestricaoFuncional.ENVIAR_CONVITES, "Motivo", null)));
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> controller.revogar(UUID.randomUUID(), auditor, new RevogarPunicaoRequest("Motivo")));
    }

    @Test
    @DisplayName("Deve negar acesso quando usuario autenticado for nulo")
    void deveNegarAcessoQuandoUsuarioNulo() {
        UUID alvoId = UUID.randomUUID();
        var reqAplicar = new AplicarPunicaoRequest(
                TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA,
                RestricaoFuncional.ENVIAR_CONVITES, "Motivo", null
        );
        var reqRevogar = new RevogarPunicaoRequest("Motivo");

        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> controller.aplicar(null, reqAplicar));
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> controller.revogar(UUID.randomUUID(), null, reqRevogar));
        assertThrows(PermissaoOrganizacaoNegadaException.class,
                () -> controller.listarHistorico(null, TipoAlvoPunicao.USUARIO, alvoId));
    }
}