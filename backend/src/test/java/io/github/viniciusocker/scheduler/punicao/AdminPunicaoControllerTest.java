package io.github.viniciusocker.scheduler.punicao;

import io.github.viniciusocker.scheduler.punicao.StatusPunicao;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.AplicarPunicaoRequest;
import io.github.viniciusocker.scheduler.punicao.dto.PunicaoDtos.PerdoarPunicaoRequest;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A autorizacao por papel global de {@code /admin/punicoes/**} (SYSADMIN e
 * OPERADOR) e responsabilidade exclusiva do {@code SecurityConfig}; estes testes
 * cobram apenas o delegamento correto para o {@link PunicaoService}. O acesso
 * negado (401/403) e validado em {@code AdminPunicoesSegurancaIntegrationTest}.
 */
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
    @DisplayName("Deve aplicar punicao e registrar o administrador autenticado como autor")
    void deveAplicarPunicao() {
        Usuario operador = usuarioComPapel(PapelGlobal.OPERADOR);
        UUID alvoId = UUID.randomUUID();
        var req = new AplicarPunicaoRequest(
                TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA,
                null, "Motivo", null
        );
        Punicao punicao = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(alvoId)
                .tipo(TipoPunicao.ADVERTENCIA)
                .motivo("Motivo")
                .aplicadoPorId(operador.getId())
                .criadoEm(Instant.now())
                .build();

        when(punicaoService.aplicar(any(), any(), any(), any(), any(), any(), any())).thenReturn(punicao);

        ResponseEntity<PunicaoResponse> res = controller.aplicar(operador, req);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals(punicao.getId(), res.getBody().id());
        verify(punicaoService).aplicar(
                TipoAlvoPunicao.USUARIO, alvoId, TipoPunicao.ADVERTENCIA,
                null, "Motivo", operador.getId(), null
        );
    }

    @Test
    @DisplayName("Deve revogar punicao informando o administrador autenticado")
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
                .ativa(false)
                .build();

        when(punicaoService.revogar(punicaoId, sysadmin.getId(), req.motivoRevogacao())).thenReturn(revogada);

        ResponseEntity<PunicaoResponse> res = controller.revogar(punicaoId, sysadmin, req);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(false, res.getBody().ativa());
        verify(punicaoService).revogar(punicaoId, sysadmin.getId(), "Revogado apos revisao");
    }

    @Test
    @DisplayName("Deve mapear o historico de punicoes do alvo para DTOs")
    void deveListarHistorico() {
        UUID alvoId = UUID.randomUUID();
        Punicao punicao = Punicao.builder()
                .id(UUID.randomUUID())
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(alvoId)
                .tipo(TipoPunicao.BLOQUEIO_TEMPORARIO)
                .motivo("Motivo")
                .aplicadoPorId(UUID.randomUUID())
                .criadoEm(Instant.now())
                .build();

        when(punicaoService.listarHistorico(TipoAlvoPunicao.USUARIO, alvoId)).thenReturn(List.of(punicao));

        ResponseEntity<List<PunicaoResponse>> res = controller.listarHistorico(TipoAlvoPunicao.USUARIO, alvoId);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(1, res.getBody().size());
        assertEquals(punicao.getId(), res.getBody().get(0).id());
        assertEquals(TipoPunicao.BLOQUEIO_TEMPORARIO, res.getBody().get(0).tipo());
        assertNull(res.getBody().get(0).restricao());
    }

    @Test
    @DisplayName("Deve perdoar punicao informando o administrador autenticado e o motivo do perdao")
    void devePerdoarPunicao() {
        Usuario operador = usuarioComPapel(PapelGlobal.OPERADOR);
        UUID punicaoId = UUID.randomUUID();
        var req = new PerdoarPunicaoRequest("Aplicada por engano");
        Punicao perdoada = Punicao.builder()
                .id(punicaoId)
                .tipoAlvo(TipoAlvoPunicao.USUARIO)
                .alvoId(UUID.randomUUID())
                .tipo(TipoPunicao.LIMITACAO)
                .motivo("Motivo")
                .aplicadoPorId(operador.getId())
                .ativa(false)
                .perdoadaEm(Instant.now())
                .perdoadaPorId(operador.getId())
                .motivoPerdao("Aplicada por engano")
                .criadoEm(Instant.now())
                .build();

        when(punicaoService.perdoar(punicaoId, operador.getId(), "Aplicada por engano")).thenReturn(perdoada);

        ResponseEntity<PunicaoResponse> res = controller.perdoar(punicaoId, operador, req);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(perdoada.getId(), res.getBody().id());
        assertEquals(StatusPunicao.PERDOADA, res.getBody().status());
        assertEquals("Aplicada por engano", res.getBody().motivoPerdao());
        verify(punicaoService).perdoar(punicaoId, operador.getId(), "Aplicada por engano");
    }
}
