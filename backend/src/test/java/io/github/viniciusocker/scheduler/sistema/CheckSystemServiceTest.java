package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.StatusOrganizacao;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckSystemServiceTest {

    @Mock
    private DataSource dataSource;
    @Mock
    private Connection connection;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private OrganizacaoRepository organizacaoRepository;

    @InjectMocks
    private CheckSystemService checkSystemService;

    @Test
    @DisplayName("Deve retornar status UP quando banco de dados estiver saudavel")
    void deveRetornarUpQuandoBancoSaudavel() throws SQLException {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true);
        when(usuarioRepository.countByStatus(StatusUsuario.ATIVO)).thenReturn(10L);
        when(usuarioRepository.countByStatus(StatusUsuario.INATIVO)).thenReturn(2L);
        when(usuarioRepository.countByStatus(StatusUsuario.EXCLUIDO)).thenReturn(1L);
        when(organizacaoRepository.countByStatus(StatusOrganizacao.ATIVA)).thenReturn(5L);
        when(organizacaoRepository.countByStatus(StatusOrganizacao.EXCLUIDA)).thenReturn(0L);

        CheckSystemResponse response = checkSystemService.verificar();

        assertEquals("UP", response.status());
        assertEquals("UP", response.bancoDados().status());
        assertEquals(10L, response.estatisticas().usuariosAtivos());
        assertEquals(5L, response.estatisticas().organizacoesAtivas());
        assertTrue(response.uptimeSegundos() >= 0);
        assertNotNull(response.timestamp());
    }

    @Test
    @DisplayName("Deve retornar DEGRADED quando banco de dados retornar invalido ou lancar excecao")
    void deveRetornarDegradedQuandoBancoFalhar() throws SQLException {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(false);

        CheckSystemResponse invalido = checkSystemService.verificar();
        assertEquals("DEGRADED", invalido.status());
        assertEquals("DOWN", invalido.bancoDados().status());

        when(dataSource.getConnection()).thenThrow(new SQLException("Falha de conexao"));
        CheckSystemResponse erro = checkSystemService.verificar();
        assertEquals("DEGRADED", erro.status());
        assertEquals("DOWN", erro.bancoDados().status());
    }
}