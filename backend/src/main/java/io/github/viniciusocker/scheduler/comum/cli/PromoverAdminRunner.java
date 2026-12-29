package io.github.viniciusocker.scheduler.comum.cli;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

/**
 * Comando de linha de comando para promover um usuario existente ao papel
 * global {@link PapelGlobal#SYSADMIN}.
 *
 * <p>Executado apenas quando a aplicacao e iniciada com
 * {@code --promote-admin=<email>}. Sem a opcao, o runner e um no-op completo e
 * a subida normal da API nao e afetada.</p>
 *
 * <p>A operacao e idempotente: caso o usuario ja possua o papel, nenhuma
 * gravacao e feita e o processo encerra com sucesso. Quando o e-mail nao
 * corresponde a nenhum usuario (ou ao usuario excluido), é registrada uma
 * mensagem de erro e o processo encerra com codigo de saida diferente de zero.</p>
 *
 * <p>Exemplos de uso:</p>
 * <pre>
 *   java -jar app.jar --spring.main.web-application-type=none --promote-admin=admin@exemplo.com
 *   ./promover-admin.sh admin@exemplo.com
 * </pre>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PromoverAdminRunner implements ApplicationRunner {

    public static final String OPCAO_PROMOVER_ADMIN = "promote-admin";

    private static final int SUCESSO = 0;
    private static final int FALHA = 1;

    private final UsuarioRepository usuarioRepository;

    @Override
    public void run(ApplicationArguments args) {
        OptionalInt codigoSaida = executar(args);
        if (codigoSaida.isPresent()) {
            System.exit(codigoSaida.getAsInt());
        }
    }

    /**
     * Avalia a opcao {@code --promote-admin} e devolve o codigo de saida
     * desejado, ou {@link OptionalInt#empty()} quando a opcao nao foi informada
     * (cenario de subida normal da aplicacao).
     */
    OptionalInt executar(ApplicationArguments args) {
        if (!args.containsOption(OPCAO_PROMOVER_ADMIN)) {
            return OptionalInt.empty();
        }

        List<String> valores = args.getOptionValues(OPCAO_PROMOVER_ADMIN);
        String email = (valores == null || valores.isEmpty()) ? null : valores.get(0);

        if (email == null || email.isBlank()) {
            log.error("[PROMOVER-ADMIN] E-mail invalido. Uso correto: --{}=<email>.", OPCAO_PROMOVER_ADMIN);
            return OptionalInt.of(FALHA);
        }

        String emailNormalizado = normalizar(email);
        return switch (promover(emailNormalizado)) {
            case PROMVIDO -> {
                log.info("[PROMOVER-ADMIN] Papel SYSADMIN concedido ao usuario {}.", emailNormalizado);
                yield OptionalInt.of(SUCESSO);
            }
            case JA_POSSEI_A_PAPEL -> {
                log.info("[PROMOVER-ADMIN] O usuario {} ja possui o papel SYSADMIN; nenhuma alteracao foi necessaria.",
                        emailNormalizado);
                yield OptionalInt.of(SUCESSO);
            }
            case USUARIO_NAO_ENCONTRADO -> {
                log.error("[PROMOVER-ADMIN] Nenhum usuario encontrado para o e-mail {}.", emailNormalizado);
                yield OptionalInt.of(FALHA);
            }
        };
    }

    /**
     * Concede o papel {@link PapelGlobal#SYSADMIN} ao usuario de e-mail informado.
     */
    Resultado promover(String email) {
        Usuario usuario = usuarioRepository
                .findByEmailAndStatusNot(normalizar(email), StatusUsuario.EXCLUIDO)
                .orElse(null);

        if (usuario == null) {
            return Resultado.USUARIO_NAO_ENCONTRADO;
        }

        if (usuario.possuiPapel(PapelGlobal.SYSADMIN)) {
            return Resultado.JA_POSSEI_A_PAPEL;
        }

        usuario.adicionarPapelGlobal(PapelGlobal.SYSADMIN);
        usuarioRepository.save(usuario);
        log.info("[PROMOVER-ADMIN] Papel SYSADMIN adicionado ao usuario id={} papeis={}",
                usuario.getId(), usuario.getPapeisGlobais());
        return Resultado.PROMVIDO;
    }

    private String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public enum Resultado {
        /** Papel concedido e persistido. */
        PROMVIDO,
        /** Usuario ja era SYSADMIN; nenhuma alteracao foi necessaria. */
        JA_POSSEI_A_PAPEL,
        /** Nao existe usuario (nao excluido) com o e-mail informado. */
        USUARIO_NAO_ENCONTRADO
    }
}
