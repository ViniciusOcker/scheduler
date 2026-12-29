package io.github.viniciusocker.scheduler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testa o despacho de {@link SchedulerApplication#main(String[])} para o pedido de ajuda.
 * O caminho de ajuda deve imprimir o guia de uso e retornar normalmente (codigo de saida 0),
 * sem inicializar o contexto Spring nem conectar ao banco — caso a aplicacao tentasse subir o
 * Spring, o teste excederia o timeout e falharia.
 */
class SchedulerApplicationCliTest {

    @ParameterizedTest
    @ValueSource(strings = {"-h", "--help"})
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    @DisplayName("main com -h/--help deve imprimir a ajuda e retornar sem iniciar o Spring")
    void ajudaDeveImprimirGuiaSemSpring(String opcao) {
        String saida = capturarSaidaSystemOut(() -> SchedulerApplication.main(new String[]{opcao}));

        assertTrue(saida.contains("Scheduler CLI"), "Saida deve conter o cabecalho da ajuda: " + saida);
        assertTrue(saida.contains("--promote-admin=<email>"));
        assertTrue(saida.contains("--demote-admin=<email>"));
        assertTrue(saida.contains("--remove-admin=<email>"));
        assertTrue(saida.contains("WebApplicationType.NONE"));
        assertTrue(saida.contains("docker compose"), "A ajuda deve orientar o uso dentro do infra-stab");
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    @DisplayName("main com --help combinado a comando administrativo deve priorizar a ajuda")
    void ajudaTemPrecedenciaSobreComandoAdmin() {
        String saida = capturarSaidaSystemOut(
                () -> SchedulerApplication.main(new String[]{"--promote-admin=a@b.com", "--help"}));

        assertTrue(saida.contains("Scheduler CLI"));
    }

    private String capturarSaidaSystemOut(Runnable acao) {
        PrintStream saidaOriginal = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream captura = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        System.setOut(captura);
        try {
            acao.run();
        } finally {
            System.setOut(saidaOriginal);
            captura.flush();
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }
}