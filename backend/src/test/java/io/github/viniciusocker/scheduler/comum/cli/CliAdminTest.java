package io.github.viniciusocker.scheduler.comum.cli;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliAdminTest {

    @ParameterizedTest
    @ValueSource(strings = {"-h", "--help"})
    @DisplayName("isAjuda deve reconhecer -h e --help como argumentos exatos")
    void isAjudaDeveReconhecerFormasCurtaLonga(String opcao) {
        assertTrue(CliAdmin.isAjuda(new String[]{opcao}));
        assertTrue(CliAdmin.isAjuda(new String[]{"--promote-admin=a@b.com", opcao}),
                "Ajuda tem precedencia mesmo combinada com outros argumentos");
    }

    @ParameterizedTest
    @ValueSource(strings = {"--promote-admin=a@b.com", "--help=x", "-help", "", "--demote-admin"})
    @DisplayName("isAjuda não deve considerar outras opções como pedido de ajuda")
    void isAjudaNaoDeveFalsamentePositivo(String argumento) {
        assertFalse(CliAdmin.isAjuda(new String[]{argumento}));
    }

    @Test
    @DisplayName("isAjuda deve ser false para argumentos vazios ou nulos")
    void isAjudaSemArgumentos() {
        assertFalse(CliAdmin.isAjuda(new String[]{}));
        assertFalse(CliAdmin.isAjuda(new String[]{null}), "Argumentos nulos devem ser ignorados");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"--server.port=0", "--spring.profiles.active=test", "-Dfoo=bar", "extra"})
    @DisplayName("interpretar deve devolver Optional.empty quando nenhum comando administrativo existe")
    void interpretarSemComandoAdmin(String argumento) {
        String[] args = argumento == null ? new String[]{} : new String[]{argumento};
        assertTrue(CliAdmin.interpretar(args).isEmpty());
    }

    @Test
    @DisplayName("interpretar deve reconhecer --promote-admin=<email> no forma --flag=valor")
    void interpretarPromoverComIgual() {
        var comando = CliAdmin.interpretar(new String[]{"--promote-admin=admin@exemplo.com"})
                .orElseThrow();

        assertEquals(CliAdmin.Acao.PROMOVER, comando.acao());
        assertEquals("admin@exemplo.com", comando.email());
    }

    @Test
    @DisplayName("interpretar deve reconhecer --promote-admin <email> no forma com espaço")
    void interpretarPromoverComEspaco() {
        var comando = CliAdmin.interpretar(new String[]{"--promote-admin", "admin@exemplo.com"})
                .orElseThrow();

        assertEquals(CliAdmin.Acao.PROMOVER, comando.acao());
        assertEquals("admin@exemplo.com", comando.email());
    }

    @ParameterizedTest
    @ValueSource(strings = {"--demote-admin=admin@exemplo.com", "--remove-admin=admin@exemplo.com"})
    @DisplayName("interpretar deve reconhecer --demote-admin e o alias --remove-admin")
    void interpretarDemoverComAlias(String argumento) {
        var comando = CliAdmin.interpretar(new String[]{argumento}).orElseThrow();

        assertEquals(CliAdmin.Acao.DEMOVER, comando.acao());
        assertEquals("admin@exemplo.com", comando.email());
    }

    @Test
    @DisplayName("interpretar deve manter e-mail nulo quando a opção é passada sem valor")
    void interpretarOpcaoSemValor() {
        var semIgual = CliAdmin.interpretar(new String[]{"--promote-admin"}).orElseThrow();
        assertNull(semIgual.email(), "--promote-admin sem valor seguinte deve resultar em e-mail nulo");

        var vazio = CliAdmin.interpretar(new String[]{"--promote-admin="}).orElseThrow();
        assertEquals("", vazio.email(), "--promote-admin= deve resultar em e-mail vazio");
    }

    @Test
    @DisplayName("interpretar deve ignorar opção administrativa seguida de outra opção (não consumir como valor)")
    void naoDeveConsumirProximaOpcaoComoValor() {
        assertThrows(IllegalArgumentException.class,
                () -> CliAdmin.interpretar(new String[]{"--promote-admin", "--demote-admin=x@y.com"}),
                "Duas opções administrativas na mesma invocacao devem ser conflito");
    }

    @Test
    @DisplayName("interpretar deve falhar com conflito quando ha mais de uma opção administrativa")
    void interpretarComComandosConflitantes() {
        assertThrows(IllegalArgumentException.class,
                () -> CliAdmin.interpretar(new String[]{"--promote-admin=a@b.com", "--demote-admin=c@d.com"}));
        assertThrows(IllegalArgumentException.class,
                () -> CliAdmin.interpretar(new String[]{"--promote-admin=a@b.com", "--remove-admin=a@b.com"}));
        assertThrows(IllegalArgumentException.class,
                () -> CliAdmin.interpretar(new String[]{"--promote-admin=a@b.com", "--promote-admin=c@d.com"}),
                "Promoção duplicada tambem e conflito");
    }

    @Test
    @DisplayName("interpretar deve ignorar argumentos nulos no meio da lista")
    void interpretarComArgumentosNulos() {
        var comando = CliAdmin.interpretar(new String[]{null, "--demote-admin=x@y.com", null})
                .orElseThrow();

        assertEquals(CliAdmin.Acao.DEMOVER, comando.acao());
        assertEquals("x@y.com", comando.email());
    }

    @Test
    @DisplayName("interpretar deve aceitar apenas um comando mesmo com outras opções Spring presentes")
    void interpretarComOutrasOpcoesSpring() {
        var comando = CliAdmin.interpretar(new String[]{
                "--spring.profiles.active=docker",
                "--promote-admin=admin@exemplo.com",
                "--server.port=0"}).orElseThrow();

        assertEquals(CliAdmin.Acao.PROMOVER, comando.acao());
        assertEquals("admin@exemplo.com", comando.email());
    }

    @Test
    @DisplayName("imprimirAjuda deve conter todas as opções, códigos de saída e exemplos")
    void ajudaDeveConterUsoCompleto() {
        var buffer = new ByteArrayOutputStream();
        CliAdmin.imprimirAjuda(new PrintStream(buffer, true, StandardCharsets.UTF_8));
        String ajuda = buffer.toString(StandardCharsets.UTF_8);

        assertTrue(ajuda.contains("-h"));
        assertTrue(ajuda.contains("--help"));
        assertTrue(ajuda.contains("--promote-admin=<email>"));
        assertTrue(ajuda.contains("--demote-admin=<email>"));
        assertTrue(ajuda.contains("--remove-admin=<email>"));
        assertTrue(ajuda.contains("SYSADMIN"));
        assertTrue(ajuda.contains("idempotente") || ajuda.contains("Idempotente"));
        assertTrue(ajuda.contains("0"));
        assertTrue(ajuda.contains("1"));
        assertTrue(ajuda.contains("WebApplicationType.NONE"));
        assertTrue(ajuda.contains("docker compose"), "Ajuda deve citar o uso dentro do infra-stab");
    }

    @Test
    @DisplayName("interpretar não deve tratar prefixos parciais como opções administrativas")
    void naoDeveConfundirComOpcoesSimilares() {
        assertTrue(CliAdmin.interpretar(new String[]{"--promote-administrador=x@y.com"}).isEmpty());
        assertTrue(CliAdmin.interpretar(new String[]{"--x-promote-admin=x@y.com"}).isEmpty());
        assertEquals(Optional.empty(), CliAdmin.interpretar(new String[]{"--remove-administrator=x"}));
    }
}