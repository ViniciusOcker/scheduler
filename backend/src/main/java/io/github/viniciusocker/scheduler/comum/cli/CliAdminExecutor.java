package io.github.viniciusocker.scheduler.comum.cli;

import io.github.viniciusocker.scheduler.usuario.PapelGlobal;
import io.github.viniciusocker.scheduler.usuario.StatusUsuario;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Executa os comandos administrativos da CLI ({@code --promote-admin}, {@code --demote-admin}
 * e alias {@code --remove-admin}) sobre o banco de dados da aplicação.
 *
 * <p>Instanciado como {@code @Component} para que a CLI possa obtê-lo a partir do contexto
 * Spring iniciado com {@code WebApplicationType.NONE} (ver
 * {@code SchedulerApplication#executarModoCli}). As operações são idempotentes e normalizam o
 * e-mail informado; usuários excluídos ({@link StatusUsuario#EXCLUIDO}) são ignorados.</p>
 *
 * <p>Códigos de saída: {@value #SUCESSO} quando a ação é concluída (ou o usuário já estava no
 * estado desejado) e {@value #FALHA} quando o e-mail é inválido, há comando conflitante ou o
 * usuário não existe.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CliAdminExecutor {

    public static final int SUCESSO = 0;
    public static final int FALHA = 1;

    private final UsuarioRepository usuarioRepository;

    /**
     * Interpreta {@code args}, executa o comando administrativo correspondente e devolve o
     * código de saída desejado. Mensagens de resumo são gravadas em {@code stdout} via logger;
     * erros são gravados em {@code stderr}.
     */
    public int executar(String[] args) {
        CliAdmin.Comando comando;
        try {
            comando = CliAdmin.interpretar(args).orElse(null);
        } catch (IllegalArgumentException e) {
            log.error("[CLI] {}", e.getMessage());
            return FALHA;
        }
        if (comando == null) {
            log.error("[CLI] Nenhum comando administrativo informado. Use -h ou --help para ver o uso.");
            return FALHA;
        }

        String email = normalizar(comando.email());
        if (email == null || email.isBlank()) {
            log.error("[CLI] E-mail ausente ou invalido. Uso correto: --{}=<email>.", flagDa(comando.acao()));
            return FALHA;
        }

        return switch (comando.acao()) {
            case PROMOVER -> executarPromover(email);
            case DEMOVER -> executarDemover(email);
        };
    }

    /**
     * Concede o papel {@link PapelGlobal#SYSADMIN} ao usuário de e-mail informado.
     */
    Resultado promover(String email) {
        Usuario usuario = buscarUsuarioNaoExcluido(email);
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

    /**
     * Revoga o papel {@link PapelGlobal#SYSADMIN} do usuário de e-mail informado. O papel base
     * {@link PapelGlobal#USUARIO} nunca é removido.
     */
    Resultado demover(String email) {
        Usuario usuario = buscarUsuarioNaoExcluido(email);
        if (usuario == null) {
            return Resultado.USUARIO_NAO_ENCONTRADO;
        }
        if (!usuario.possuiPapel(PapelGlobal.SYSADMIN)) {
            return Resultado.JA_NAO_POSSEI_A_PAPEL;
        }
        usuario.removerPapelGlobal(PapelGlobal.SYSADMIN);
        usuarioRepository.save(usuario);
        log.info("[DEMOTE-ADMIN] Papel SYSADMIN removido do usuario id={} papeis={}",
                usuario.getId(), usuario.getPapeisGlobais());
        return Resultado.DEMOTIDO;
    }

    private int executarPromover(String email) {
        return switch (promover(email)) {
            case PROMVIDO -> {
                log.info("[PROMOVER-ADMIN] Resumo: papel SYSADMIN concedido ao usuario {}.", email);
                yield SUCESSO;
            }
            case JA_POSSEI_A_PAPEL -> {
                log.info("[PROMOVER-ADMIN] Resumo: o usuario {} ja possui o papel SYSADMIN; "
                        + "nenhuma alteracao foi necessaria.", email);
                yield SUCESSO;
            }
            case USUARIO_NAO_ENCONTRADO -> {
                log.error("[PROMOVER-ADMIN] Nenhum usuario encontrado para o e-mail {}.", email);
                yield FALHA;
            }
            default -> FALHA;
        };
    }

    private int executarDemover(String email) {
        return switch (demover(email)) {
            case DEMOTIDO -> {
                log.info("[DEMOTE-ADMIN] Resumo: papel SYSADMIN revogado do usuario {}.", email);
                yield SUCESSO;
            }
            case JA_NAO_POSSEI_A_PAPEL -> {
                log.info("[DEMOTE-ADMIN] Resumo: o usuario {} nao possui o papel SYSADMIN; "
                        + "nenhuma alteracao foi necessaria.", email);
                yield SUCESSO;
            }
            case USUARIO_NAO_ENCONTRADO -> {
                log.error("[DEMOTE-ADMIN] Nenhum usuario encontrado para o e-mail {}.", email);
                yield FALHA;
            }
            default -> FALHA;
        };
    }

    private Usuario buscarUsuarioNaoExcluido(String email) {
        return usuarioRepository
                .findByEmailAndStatusNot(normalizar(email), StatusUsuario.EXCLUIDO)
                .orElse(null);
    }

    private String normalizar(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private String flagDa(CliAdmin.Acao acao) {
        return acao == CliAdmin.Acao.PROMOVER ? CliAdmin.OPCAO_PROMOVER : CliAdmin.OPCAO_DEMOVER;
    }

    /** Resultados possíveis das operações de promoção/revogação de {@code SYSADMIN}. */
    public enum Resultado {
        /** Papel SYSADMIN concedido e persistido. */
        PROMVIDO,
        /** Usuário já era SYSADMIN (promoção); nenhuma alteração foi necessária. */
        JA_POSSEI_A_PAPEL,
        /** Papel SYSADMIN revogado e persistido. */
        DEMOTIDO,
        /** Usuário não era SYSADMIN (revogação); nenhuma alteração foi necessária. */
        JA_NAO_POSSEI_A_PAPEL,
        /** Não existe usuário (não excluído) com o e-mail informado. */
        USUARIO_NAO_ENCONTRADO
    }
}