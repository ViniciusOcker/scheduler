package io.github.viniciusocker.scheduler.comum.cli;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Utilitários de interpretação das opções administrativas de linha de comando do Scheduler.
 *
 * <p>Os comandos administrativos ({@code --promote-admin}, {@code --demote-admin} e o alias
 * {@code --remove-admin}) são tratados pela classe principal da aplicação antes da subida do
 * servidor web: quando detectada uma opção administrativa, o contexto Spring é iniciado com
 * {@code WebApplicationType.NONE} (a porta 8080 não é ocupada), a ação é executada por
 * {@link CliAdminExecutor} e o processo encerra com código {@code 0} (sucesso) ou {@code 1}
 * (falha). A opção {@code -h}/{@code --help} imprime o guia de uso e encerra com código {@code 0}
 * sem inicializar o Spring nem conectar ao banco.</p>
 *
 * <p>Forms aceitos para cada opção: {@code --promote-admin=<email>} e
 * {@code --promote-admin <email>} (o e-mail pode conter espaços, que serão normalizados pelo
 * executor).</p>
 */
public final class CliAdmin {

    public static final String OPCAO_AJUDA_CURTA = "-h";
    public static final String OPCAO_AJUDA = "--help";
    public static final String OPCAO_PROMOVER = "promote-admin";
    public static final String OPCAO_DEMOVER = "demote-admin";
    public static final String OPCAO_DEMOVER_ALIAS = "remove-admin";

    private CliAdmin() {
    }

    /** Ação administrativa solicitada na linha de comando. */
    public enum Acao {
        /** Conceder {@code PapelGlobal.SYSADMIN}. */
        PROMOVER,
        /** Revogar {@code PapelGlobal.SYSADMIN}. */
        DEMOVER
    }

    /**
     * Comando administrativo interpretado.
     *
     * @param acao   ação solicitada ({@link Acao#PROMOVER} ou {@link Acao#DEMOVER})
     * @param email  e-mail bruto informado (pode ser {@code null}/vazio quando a opção foi
     *               passada sem valor; a validação final é responsabilidade do executor)
     */
    public record Comando(Acao acao, String email) {
    }

    /**
     * Indica se a ajuda foi solicitada ({@code -h} ou {@code --help} como argumento exato).
     * A ajuda tem precedência sobre qualquer outro comando: quando presente, a aplicação imprime
     * o guia de uso e encerra com código {@code 0} sem inicializar o Spring.
     */
    public static boolean isAjuda(String[] args) {
        for (String arg : args) {
            if (arg != null && (OPCAO_AJUDA_CURTA.equals(arg) || OPCAO_AJUDA.equals(arg))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Interpreta os argumentos e devolve o comando administrativo informado.
     *
     * @return {@link Optional#empty()} quando nenhuma opção administrativa está presente;
     *         caso contrário, o primeiro (único) comando encontrado
     * @throws IllegalArgumentException quando há mais de uma opção administrativa na mesma
     *         invocação (comandos conflitantes/duplicados)
     */
    public static Optional<Comando> interpretar(String[] args) {
        List<Comando> encontrados = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg == null) {
                continue;
            }
            String nome = arg;
            String valor = null;
            int indiceIgual = arg.indexOf('=');
            if (indiceIgual >= 0) {
                nome = arg.substring(0, indiceIgual);
                valor = arg.substring(indiceIgual + 1);
            }
            Acao acao = acaoDaOpcao(nome);
            if (acao == null) {
                continue;
            }
            if (valor == null && i + 1 < args.length
                    && args[i + 1] != null && !args[i + 1].startsWith("-")) {
                valor = args[++i];
            }
            encontrados.add(new Comando(acao, valor));
        }
        if (encontrados.isEmpty()) {
            return Optional.empty();
        }
        if (encontrados.size() > 1) {
            throw new IllegalArgumentException(
                    "Apenas um comando administrativo por invocacao e permitido "
                            + "(--%s, --%s ou --%s).".formatted(
                            OPCAO_PROMOVER, OPCAO_DEMOVER, OPCAO_DEMOVER_ALIAS));
        }
        return Optional.of(encontrados.get(0));
    }

    /**
     * Imprime o guia de uso da CLI em {@code stdout}. Chamado quando {@code -h}/{@code --help}
     * é informado, sem inicializar o contexto Spring.
     */
    public static void imprimirAjuda(PrintStream saida) {
        saida.printf("""
                Scheduler CLI - gestao de papeis globais de usuarios.

                As opcoes administrativas abaixo NAO iniciam o servidor web (a porta 8080
                permanece livre): o contexto Spring e iniciado com WebApplicationType.NONE,
                a acao e executada e o processo encerra com codigo 0 (sucesso) ou 1 (falha).

                Uso:
                  java -jar app.jar                          inicia a API normalmente
                  java -jar app.jar -h | --help              exibe esta ajuda e sai (codigo 0)
                  java -jar app.jar --promote-admin=<email>  concede o papel SYSADMIN ao usuario
                  java -jar app.jar --demote-admin=<email>   revoga o papel SYSADMIN do usuario

                Opcoes:
                  -h, --help                Exibe esta ajuda e encerra com codigo 0, sem
                                           inicializar o Spring nem conectar ao banco.
                                          --%s=<email>
                                          Concede PapelGlobal.SYSADMIN ao usuario do e-mail
                                          informado. Idempotente: se o usuario ja for SYSADMIN,
                                          nada e alterado e o codigo de saida e 0.
                                          --%s=<email>
                                          Revoga PapelGlobal.SYSADMIN do usuario do e-mail
                                          informado. Idempotente: se o usuario nao for SYSADMIN,
                                          nada e alterado e o codigo de saida e 0.
                                          --%s=<email>
                                          Alias de --%s.

                Codigos de saida:
                  0  acao concluida (ou o usuario ja estava no estado desejado)
                  1  usuario nao encontrado, e-mail ausente/invalido, comandos conflitantes
                     ou falha ao iniciar o contexto/conectar ao banco

                Observacoes:
                  * O e-mail e normalizado (trim + minusculas) e comparado apenas com usuarios
                    nao excluidos.
                  * O papel base USUARIO nunca e removido; somente SYSADMIN e concedido/retirado.
                  * Sem opcoes administrativas, a aplicacao inicia normalmente com o perfil
                    configurado (WEB).

                Exemplos:
                  java -jar app.jar --promote-admin=admin@exemplo.com
                  ./scripts/scheduler-cli.sh --demote-admin=admin@exemplo.com
                  docker compose -f infra/infra-stab/docker-compose.yml exec back \\
                    java -jar /app/app.jar --promote-admin=admin@exemplo.com
                """.formatted(
                OPCAO_PROMOVER, OPCAO_DEMOVER, OPCAO_DEMOVER_ALIAS, OPCAO_DEMOVER));
    }

    private static Acao acaoDaOpcao(String nome) {
        return switch (nome) {
            case "--" + OPCAO_PROMOVER -> Acao.PROMOVER;
            case "--" + OPCAO_DEMOVER, "--" + OPCAO_DEMOVER_ALIAS -> Acao.DEMOVER;
            default -> null;
        };
    }
}