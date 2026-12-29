package io.github.viniciusocker.scheduler.sistema;

import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.StatusOrganizacao;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.CheckSystemResponse;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.EstatisticasPlataforma;
import io.github.viniciusocker.scheduler.sistema.dto.SistemaDtos.StatusBancoDados;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.sql.Connection;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class CheckSystemService {

    private final DataSource dataSource;
    private final UsuarioRepository usuarioRepository;
    private final OrganizacaoRepository organizacaoRepository;

    @Transactional(readOnly = true)
    public CheckSystemResponse verificar() {
        StatusBancoDados dbStatus = verificarBanco();
        long uptimeSegundos = ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;

        EstatisticasPlataforma stats = new EstatisticasPlataforma(
                usuarioRepository.countByStatus(StatusUsuario.ATIVO),
                usuarioRepository.countByStatus(StatusUsuario.INATIVO),
                usuarioRepository.countByStatus(StatusUsuario.EXCLUIDO),
                organizacaoRepository.countByStatus(StatusOrganizacao.ATIVA),
                organizacaoRepository.countByStatus(StatusOrganizacao.EXCLUIDA)
        );

        String statusGeral = "UP".equals(dbStatus.status()) ? "UP" : "DEGRADED";

        return new CheckSystemResponse(
                statusGeral,
                Instant.now(),
                uptimeSegundos,
                dbStatus,
                stats
        );
    }

    private StatusBancoDados verificarBanco() {
        long inicio = System.currentTimeMillis();
        try (Connection connection = dataSource.getConnection()) {
            boolean valido = connection.isValid(2);
            long latencia = System.currentTimeMillis() - inicio;
            return new StatusBancoDados(valido ? "UP" : "DOWN", latencia);
        } catch (Exception e) {
            long latencia = System.currentTimeMillis() - inicio;
            return new StatusBancoDados("DOWN", latencia);
        }
    }
}