package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.organizacao.excecao.PermissaoOrganizacaoNegadaException;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.EstatisticasPlataforma;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.StatusBancoDados;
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
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminSistemaControllerTest {

    @Mock
    private CheckSystemService checkSystemService;

    @InjectMocks
    private AdminSistemaController controller;

    @Test
    @DisplayName("Deve retornar checksystem quando usuario for SYSADMIN")
    void deveRetornarCheckSystemParaSysAdmin() {
        Usuario sysadmin = Usuario.builder().papeisGlobais(Set.of(PapelGlobal.SYSADMIN)).build();
        var esperado = new CheckSystemResponse(
                "UP", Instant.now(), 120L,
                new StatusBancoDados("UP", 5L),
                new EstatisticasPlataforma(1, 0, 0, 1, 0)
        );
        when(checkSystemService.verificar()).thenReturn(esperado);

        ResponseEntity<CheckSystemResponse> response = controller.checkSystem(sysadmin);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(esperado, response.getBody());
    }

    @Test
    @DisplayName("Deve negar acesso quando usuario for nulo ou nao for SYSADMIN")
    void deveNegarAcessoParaNaoSysAdmin() {
        Usuario comum = Usuario.builder().papeisGlobais(Set.of(PapelGlobal.USUARIO)).build();
        Usuario operador = Usuario.builder().papeisGlobais(Set.of(PapelGlobal.OPERADOR)).build();

        assertThrows(PermissaoOrganizacaoNegadaException.class, () -> controller.checkSystem(null));
        assertThrows(PermissaoOrganizacaoNegadaException.class, () -> controller.checkSystem(comum));
        assertThrows(PermissaoOrganizacaoNegadaException.class, () -> controller.checkSystem(operador));
    }
}