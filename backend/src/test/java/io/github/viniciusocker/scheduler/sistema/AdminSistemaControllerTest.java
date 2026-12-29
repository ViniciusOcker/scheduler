package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.EstatisticasPlataforma;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.StatusBancoDados;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * O acesso exclusivo a SYSADMIN em {@code /admin/sistema/**} e garantido pelo
 * {@code SecurityConfig}; o teste cobre apenas o delegamento para o
 * {@link CheckSystemService}. O acesso negado (401/403) e validado em
 * {@code AdminSistemaSegurancaIntegrationTest}.
 */
@ExtendWith(MockitoExtension.class)
class AdminSistemaControllerTest {

    @Mock
    private CheckSystemService checkSystemService;

    @InjectMocks
    private AdminSistemaController controller;

    @Test
    @DisplayName("Deve retornar o checksystem quando autorizado pelo SecurityConfig")
    void deveRetornarCheckSystem() {
        var esperado = new CheckSystemResponse(
                "UP", Instant.now(), 120L,
                new StatusBancoDados("UP", 5L),
                new EstatisticasPlataforma(1, 0, 0, 1, 0)
        );
        when(checkSystemService.verificar()).thenReturn(esperado);

        ResponseEntity<CheckSystemResponse> response = controller.checkSystem();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(esperado, response.getBody());
        verify(checkSystemService).verificar();
    }
}
