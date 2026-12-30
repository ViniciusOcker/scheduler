package io.github.viniciusocker.scheduler;

import io.github.viniciusocker.scheduler.comum.cli.CliAdmin;
import io.github.viniciusocker.scheduler.comum.cli.CliAdminExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableScheduling;

@Slf4j
@SpringBootApplication
// Habilita os @Scheduled dos jobs de ciclo de vida (inativação/purga). Sem esta
// anotação os jobs eram registrados mas nunca executados — anomalias de
// registros EXCLUIDOS além do prazo acumulavam-se indefinidamente.
@EnableScheduling
public class SchedulerApplication {

	public static void main(String[] args) {
		if (CliAdmin.isAjuda(args)) {
			CliAdmin.imprimirAjuda(System.out);
			return;
		}
		if (possuiComandoAdmin(args)) {
			System.exit(executarModoCli(args));
			return;
		}
		SpringApplication.run(SchedulerApplication.class, args);
	}

	/**
	 * Executa um comando administrativo ({@code --promote-admin}, {@code --demote-admin} ou
	 * alias {@code --remove-admin}) sem iniciar o servidor web: o contexto Spring é criado com
	 * {@link WebApplicationType#NONE} (a porta configurada em {@code server.port} não é
	 * vinculada), a ação é executada por {@link CliAdminExecutor} e o contexto é encerrado
	 * novamente antes do retorno.
	 *
	 * @return código de saída {@value CliAdminExecutor#SUCESSO} em caso de sucesso (incluindo
	 *         idempotência) ou {@value CliAdminExecutor#FALHA} em caso de falha
	 */
	static int executarModoCli(String[] args) {
		ConfigurableApplicationContext contexto = null;
		try {
			contexto = iniciarContextoCli(args);
			return contexto.getBean(CliAdminExecutor.class).executar(args);
		} catch (Exception e) {
			log.error("[CLI] Falha ao executar comando administrativo: {}", e.getMessage());
			return CliAdminExecutor.FALHA;
		} finally {
			fecharContexto(contexto);
		}
	}

	/**
	 * Inicia o contexto Spring em modo CLI (sem servidor web). Visível para testes de
	 * integração, que podem verificar a ausência de contexto web e o funcionamento dos beans.
	 */
	static ConfigurableApplicationContext iniciarContextoCli(String[] args) {
		return new SpringApplicationBuilder(SchedulerApplication.class)
				.web(WebApplicationType.NONE)
				.run(args);
	}

	private static boolean possuiComandoAdmin(String[] args) {
		try {
			return CliAdmin.interpretar(args).isPresent();
		} catch (IllegalArgumentException e) {
			// Comandos conflitantes: delega a mensagem de erro ao executor (código de saída 1).
			return true;
		}
	}

	private static void fecharContexto(ConfigurableApplicationContext contexto) {
		if (contexto == null) {
			return;
		}
		try {
			contexto.close();
		} catch (Exception e) {
			log.warn("[CLI] Falha ao encerrar o contexto: {}", e.getMessage());
		}
	}

}