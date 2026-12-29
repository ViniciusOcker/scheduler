# Arquitetura do Backend

API REST em Java 25 / Spring Boot 4.2.1 com Spring Security stateless, JPA/Hibernate, H2 em memória nos perfis `dev` e `test` e PostgreSQL nos perfis `docker`/containerizado. Build via Maven (`mvnw`), Lombok e JaCoCo.

## Organização de pacotes

Pacotes organizados por domínio (*package by feature* — ver ADR 0001), sob `io.github.viniciusocker.scheduler`:

| Pacote | Conteúdo |
|--------|----------|
| `comum` | Infraestrutura transversal: `config/OpenApiConfig` (Swagger apenas no perfil `dev`), `excecao/GlobalExceptionHandler` + `NegocioException` (RFC 7807 / `ProblemDetail`), `seguranca/JwtService`, `JwtAuthFilter` e `SecurityConfig`, `cli/CliAdmin` (interpretador das opções de linha de comando e guia de uso) e `cli/CliAdminExecutor` (execução idempotente de promoção/revogação de `SYSADMIN`). |
| `usuario` | `Usuario`, `UsuarioRepository`, `UsuarioService`, `AuthController` (`/auth`), `UsuarioController` (`/usuarios`), `AdminUsuarioController` (`/admin/usuarios`), `UsuarioCicloVidaScheduler`, enums `PapelGlobal` e `StatusUsuario`, DTOs (`dto/AuthDtos`) e exceções próprias. |
| `organizacao` | `Organizacao`, `MembroOrganizacao`, `ConviteOrganizacao`, `AuditoriaOrganizacao` e repositórios; `OrganizacaoService`; controllers `OrganizacaoController` (`/organizacoes`), `ConviteController` (`/convites`) e `AdminOrganizacaoController` (`/admin/organizacoes`); `OrganizacaoCicloVidaScheduler`; eventos `evento/OrganizacaoEvento` + `AuditoriaOrganizacaoListener` (persistem auditoria de forma imutável); DTOs (`dto/OrganizacaoDtos`), enums `PapelOrganizacao`, `StatusOrganizacao`, `StatusConvite`, `TipoAcaoAuditoria` e exceções. |
| `punicao` | `Punicao`, `PunicaoRepository`, `PunicaoService`, `AdminPunicaoController` (`/admin/punicoes`), enums `TipoAlvoPunicao`, `TipoPunicao`, `RestricaoFuncional`, DTOs e exceções. |
| `sistema` | `AdminSistemaController` (`/admin/sistema`), `CheckSystemService` (saúde da API/banco, uptime e estatísticas globais) e DTOs (`dto/SistemaDtos`). |

Nomes de domínio em português sem acento; sufixos técnicos em inglês (ver ADR 0002).

## Autenticação JWT

* **Geração:** `JwtService` assina tokens HS256 (biblioteca JJWT 0.12.6) com `subject = UUID do usuário`, claim `papeis` (papéis globais) e expiração configurável em `security.jwt.expiration-seconds` (padrão 14400s / 4h; aceita entre 3600s e 14400s). A chave `security.jwt.secret-key` deve ter entre 32 e 128 bytes; se ausente, gera chave aleatória em memória.
* **Login:** `UsuarioService.autenticar` normaliza o e-mail, busca usuário não excluído, valida senha com BCrypt, registra login/atividade (`ultimoLoginEm`, `ultimaAtividadeEm`, reativa `INATIVO` para `ATIVO`) e retorna `TokenResponse(token, tipo="Bearer", expiraEmSegundos)`.
* **Validação:** `JwtAuthFilter` (registrado antes de `UsernamePasswordAuthenticationFilter`) extrai o token do header `Authorization: Bearer ...`, carrega o usuário pelo UUID, exige `status == ATIVO` e injeta no `SecurityContext` as authorities `ROLE_<PapelGlobal>`. Tokens inválidos/expirados são ignorados (segue sem autenticação).
* **Senhas:** `BCryptPasswordEncoder` como bean em `SecurityConfig`.

## Regras do `SecurityConfig`

Sessões `STATELESS`, CSRF desabilitado, CORS aplicado a `/**` (origens em `security.cors.allowed-origins`, métodos `GET, POST, PUT, PATCH, DELETE, OPTIONS`, headers `Authorization, Content-Type`, header exposto `Location`).

Ordem dos matchers (mais específico primeiro):

| Matcher | Acesso |
|---------|--------|
| `POST /auth/registrar`, `POST /auth/login` | `permitAll` |
| `/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs/**` | `permitAll` somente quando `springdoc.swagger-ui.enabled=true` (perfil `dev`) |
| `/h2-console/**` | `permitAll` somente quando `spring.h2.console.enabled=true` (perfil `dev`) |
| `/admin/organizacoes/*/restaurar` | `SYSADMIN` ou `OPERADOR` |
| `/admin/organizacoes/**` | `SYSADMIN`, `OPERADOR` ou `AUDITOR` |
| `/admin/usuarios/**` | `SYSADMIN`, `OPERADOR` ou `AUDITOR` |
| `/admin/punicoes/**` | `SYSADMIN` ou `OPERADOR` |
| `/admin/sistema/**` | `SYSADMIN` |
| Qualquer outra rota | autenticado (`anyRequest().authenticated()`) |

Além do filtro central do `SecurityConfig`, os serviços mantêm regras de domínio próprias (dono/membro, senha, prazo de restauração e escopo de punição). Controles administrativos redundantes não devem ser reimplementados em controllers ou serviços.

### Papéis

* **Globais (`PapelGlobal`):** `USUARIO` (papel base, não removível), `OPERADOR` (moderação/suporte, punições não permanentes e restauração de organizações), `AUDITOR` (leitura/auditoria global), `SYSADMIN` (acesso irrestrito, incluindo checksystem).
* **Da organização (`PapelOrganizacao`):** `GERENCIA`, `SECRETARIA`, `ATENDENTE`; o dono (`Organizacao.dono`) é marcado separadamente por `ehDono` (o dono é cadastrado como membro com papel `GERENCIA`).

## Autorização centralizada e verificações redundantes

Os papéis globais são validados pelo `SecurityConfig`; controllers e serviços não devem repetir checagens como `isSysAdmin`, `isOperadorOuSuperior` ou `podeAuditarGlobalmente` para rotas já cobertas por matchers. Regras de domínio continuam localmente: dono/membro de organização, senha atual, papel interno e escopo de convite. Para as rotas administrativas, a ordem é sempre específica antes de wildcard: `POST /admin/organizacoes/*/restaurar` primeiro, depois `/admin/organizacoes/**`, `/admin/usuarios/**`, `/admin/punicoes/**` e `/admin/sistema/**`.

## CLI administrativa (`SchedulerApplication.main`)

A entrada da aplicação inspeciona `args` **antes** de subir o Spring e segue um de três caminhos:

1. **Ajuda** (`-h` ou `--help` como argumento exato): `CliAdmin.imprimirAjuda` grava o guia de uso em `stdout` e o método retorna — código de saída `0`, **sem** inicializar o contexto Spring, conectar ao banco ou abrir porta.
2. **Comando administrativo** (`--promote-admin=<email>`, `--demote-admin=<email>` ou o alias `--remove-admin=<email>`): `SchedulerApplication.executarModoCli` inicia o contexto via `new SpringApplicationBuilder(SchedulerApplication.class).web(WebApplicationType.NONE).run(args)` — portanto **sem servidor web embutido** (a porta `server.port` não é vinculada, evitando conflito com uma API já em execução) —, obtém o bean `CliAdminExecutor`, executa a ação, fecha o contexto de forma limpa (`finally`) e devolve `System.exit(0|1)`.
3. **Sem opção administrativa**: `SpringApplication.run(...)` — a subida web normal permanece inalterada.

`CliAdmin.interpretar` aceita as formas `--flag=<email>` e `--flag <email>`, ignora opções não administrativas (ex.: `--server.port=0`) e lança `IllegalArgumentException` quando há mais de uma opção administrativa na mesma invocação (tratada como erro de uso, código `1`). `CliAdminExecutor` normaliza o e-mail (trim + minúsculas), ignora usuários `EXCLUIDO`, é idempotente (não grava quando o usuário já possui/não possui o papel desejado) e preserva o papel base `USUARIO` (`Usuario.removerPapelGlobal` recusa removê-lo). Códigos de saída: `0` para sucesso/idempotência e `1` para usuário inexistente, e-mail ausente/inválido, conflito de comandos ou falha ao iniciar o contexto. Um wrapper POSIX (`backend/scripts/scheduler-cli.sh`, copiado para `/app/scheduler-cli.sh` no `Dockerfile`) localiza/empacota o JAR e repassa os argumentos.

## Endpoints implementados

### Autenticação e usuários
| Método | Rota | Descrição |
|--------|------|-----------|
| `POST` | `/auth/registrar` | Cadastra usuário (papel base `USUARIO`, status `ATIVO`); retorna `201` + `Location: /usuarios/{id}` |
| `POST` | `/auth/login` | Autentica e retorna token JWT |
| `GET` | `/usuarios/me` | Perfil do usuário autenticado |
| `GET` | `/usuarios/buscar` | Busca paginada de usuários ativos por nome/sobrenome/e-mail (termo mínimo de 3 caracteres) |
| `GET` | `/usuarios/me/punicoes` | Lista as punições ativas e históricas do usuário autenticado, todas escopadas pelo próprio `Usuario` principal; inclui tipo, restrição, motivo, `ativa`, `criadoEm` e `expiraEm` |
| `GET` | `/admin/usuarios` | Listagem paginada administrativa com filtros `termo`, `status`, `papel` |

### Organizações, membros e convites
| Método | Rota | Descrição |
|--------|------|-----------|
| `POST` | `/organizacoes` | Cria organização (usuário vira dono e membro `GERENCIA`) |
| `GET` | `/organizacoes/minhas` | Organizações ativas do usuário, paginadas, filtros `nome` e `papel` |
| `GET` | `/organizacoes/{id}` | Detalhes para membro da organização |
| `PATCH` | `/organizacoes/{id}/nome` | Renomeia (somente dono) |
| `DELETE` | `/organizacoes/{id}` | Exclusão lógica com confirmação de senha (somente dono) |
| `POST` | `/organizacoes/{id}/transferir-posse` | Transfere posse para membro com confirmação de senha (somente dono) |
| `GET` | `/organizacoes/{id}/membros` | Membros paginados (membro ou admin global), filtros `termo` e `papel` |
| `PATCH` | `/organizacoes/{id}/membros/{usuarioId}/papel` | Altera papel do membro (dono ou `GERENCIA`) |
| `DELETE` | `/organizacoes/{id}/membros/{usuarioId}` | Remove membro (dono ou `GERENCIA`) |
| `DELETE` | `/organizacoes/{id}/membros/me` | Sai da organização (não permitido ao dono) |
| `GET` | `/organizacoes/{id}/auditoria` | Histórico de auditoria (dono/`GERENCIA` ou admin global) |
| `POST` | `/organizacoes/{id}/convites` | Envia convite com validade de 7 dias (dono/`GERENCIA`) |
| `GET` | `/organizacoes/{id}/convites` | Lista convites paginados, filtro `status` |
| `DELETE` | `/organizacoes/{id}/convites/{conviteId}` | Cancela convite pendente |
| `GET` | `/convites/me` | Convites pendentes do e-mail do usuário |
| `POST` | `/convites/{conviteId}/aceitar` | Aceita convite e torna-se membro |
| `POST` | `/convites/{conviteId}/recusar` | Recusa convite |
| `GET` | `/admin/organizacoes` | Lista administrativa paginada, filtros `nome` e `status` |
| `POST` | `/admin/organizacoes/{id}/restaurar` | Restaura organização excluída dentro de 30 dias (`OPERADOR`/`SYSADMIN`) |

### Punições
| Método | Rota | Descrição |
|--------|------|-----------|
| `POST` | `/admin/punicoes` | Aplica punição (`ADVERTENCIA`, `LIMITACAO`, `BLOQUEIO_TEMPORARIO`, `BLOQUEIO_PERMANENTE`) a `USUARIO` ou `ORGANIZACAO` |
| `POST` | `/admin/punicoes/{id}/revogar` | Revoga punição ativa com motivo |
| `GET` | `/admin/punicoes?tipoAlvo=...&alvoId=...` | Histórico de punições do alvo |

Regras em `PunicaoService`: `LIMITACAO` exige `RestricaoFuncional` válida para o alvo e expiração futura; `BLOQUEIO_TEMPORARIO` exige expiração futura e é promovido a `BLOQUEIO_PERMANENTE` no 3º strike (contando bloqueios temporários e permanentes); `ADVERTENCIA`/`BLOQUEIO_PERMANENTE` não aceitam expiração. `validarPermissaoEscrita` e `validarRestricao` são chamadas por `OrganizacaoService` para bloquear criação de organização, aceite de convites, envio de convites e edição de dados da organização. Restrições de usuário: `CRIAR_ORGANIZACAO`, `ACEITAR_CONVITES`; de organização: `ENVIAR_CONVITES`, `EDITAR_DADOS_ORGANIZACAO`, `CRIAR_NOVOS_AGENDAMENTOS`.

### Sistema
| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/admin/sistema/check` | Status geral (`UP`/`DEGRADED`), timestamp, uptime em segundos, status/latência do banco e contagens de usuários/organizações por status |

## Persistência (H2 em `dev`/`test`, PostgreSQL em `docker`)

O schema é gerenciado **exclusivamente pelo Liquibase** (`spring-boot-starter-liquibase`): o changelog mestre fica em `src/main/resources/db/changelog/db.changelog-master.yaml` (configurado via `spring.liquibase.change-log` em `application.yaml`) e o baseline V1 em `db/changelog/v1_baseline.yaml` — um changeset por tabela, com SQL explícito portável entre PostgreSQL 17 e H2 (`MODE=PostgreSQL`): `UUID`, `TIMESTAMP WITH TIME ZONE` (para `Instant`), `BOOLEAN`, constraints nomeadas (`pk_*`, `fk_*`, `uk_*`) e índices (`idx_*`). O Hibernate roda com **`ddl-auto: validate` em todos os perfis** — ele apenas confirma o alinhamento entidade × schema a cada inicialização e nunca cria/altera tabelas. **Regra do projeto (ADR 0005): toda alteração de entidade/schema exige um novo changeset; nunca reverter para `ddl-auto: update`/`create-drop`.** Bancos já populados (ex.: volume do `infra-stab` criado antes do Liquibase) são absorvidos via `changelogSync`/reset de volume — ver `docs/infraestrutura.md`.

No perfil `dev` (padrão) a aplicação usa H2 em memória (`jdbc:h2:mem:scheduler_dev;MODE=PostgreSQL`) com console em `/h2-console`; no perfil `test` usa H2 em memória dedicado (`scheduler_test`) e o Maven Surefire ativa `spring.profiles.active=test` por padrão — o Liquibase aplica o baseline do zero a cada execução de testes (o H2 em memória é recriado por JVM) e o `LiquibaseBaselineIntegrationTest` valida tabelas, changesets, FKs, unique, índices e tipos. O perfil `docker` (usado por `backend/Dockerfile`) conecta ao PostgreSQL via variáveis de ambiente. Tabelas do domínio (criadas pelo baseline V1 a partir das entidades JPA):

| Tabela | Colunas principais |
|--------|--------------------|
| `usuarios` | `id` (UUID), `nome`, `sobrenome`, `email`, `senha_hash`, `status` (`ATIVO`/`INATIVO`/`EXCLUIDO`), `ultimo_login_em`, `ultima_atividade_em`, `excluido_em`, `exclusao_fisica_prevista_para`, `criado_em`, `alterado_em`. Índices em `email` e `(status, ultima_atividade_em)`. |
| `usuario_papeis_globais` | `usuario_id`, `papel` (`@ElementCollection`/`@CollectionTable`, `EAGER`). |
| `organizacoes` | `id`, `nome`, `dono_id` (FK `usuarios`), `status` (`ATIVA`/`EXCLUIDA`), `ultima_atividade_em`, `excluida_em`, `exclusao_fisica_prevista_para`, `criado_em`, `alterado_em`. Índice em `(status, ultima_atividade_em)`. |
| `membros_organizacao` | `id`, `organizacao_id`, `usuario_id`, `papel` (`PapelOrganizacao`), `criado_em`; unicidade `(organizacao_id, usuario_id)`. |
| `convites_organizacao` | `id`, `organizacao_id`, `email_convidado`, `papel`, `convidado_por_id`, `status` (`PENDENTE`/`ACEITO`/`RECUSADO`/`CANCELADO`/`EXPIRADO`), `expira_em`, `criado_em`, `alterado_em`. Índice em `(email_convidado, status)`. |
| `auditoria_organizacao` | `id`, `organizacao_id`, `ator_usuario_id`, `ator_nome_email`, `acao` (`TipoAcaoAuditoria`), `detalhes`, `criado_em`; registros imutáveis (`@PreUpdate` lança exceção). Índice em `(organizacao_id, criado_em)`. |
| `punicoes` | `id`, `tipo_alvo`, `alvo_id`, `tipo`, `restricao`, `motivo`, `aplicado_por_id`, `expira_em`, `ativa`, `revogada_em`, `revogada_por_id`, `motivo_revogacao`, `criado_em`. Índice em `(tipo_alvo, alvo_id, ativa)`. |

Consultas JPQL com filtros opcionais de texto usam `CAST(:param AS string)` para compatibilidade com parâmetros nulos.

## Ciclo de vida e auditoria

* **Auditoria:** `OrganizacaoService` publica `OrganizacaoEvento` e `AuditoriaOrganizacaoListener` persiste `AuditoriaOrganizacao` (ações: criação, renomeação, convite enviado/aceito/recusado/cancelado, membro saiu/removido, papel alterado, posse transferida, exclusão lógica, exclusão revertida).
* **Exclusão lógica:** organizações e usuários excluídos recebem `exclusaoFisicaPrevistaPara = agora + 30 dias`; restauração de organização é feita por `OPERADOR`/`SYSADMIN` apenas dentro desse prazo.
* **Schedulers:** `OrganizacaoCicloVidaScheduler` inativa/exclui organizações sem atividade há 180 dias (cron `0 0 3 * * *`), executa purga física após o prazo de 30 dias (`0 30 3 * * *`) removendo auditoria, convites, membros e organização; `UsuarioCicloVidaScheduler` inativa usuários `ATIVO` sem atividade há 180 dias (`0 0 2 * * *`) e remove usuários `EXCLUIDO` após o prazo (`0 30 2 * * *`). Observação: `@EnableScheduling` não está presente em `SchedulerApplication`, portanto os métodos `@Scheduled` só são executados se o agendamento for habilitado (ou invocados diretamente).

## Erros e OpenAPI

* `GlobalExceptionHandler` retorna `ProblemDetail` (RFC 7807) com `type`, `title`, `status`, `detail`, `timestamp` e mapa `erros` para validação; mapeia `409` (e-mail cadastrado), `401` (credenciais), `403` (inativo/bloqueado, permissão negada, alvo punido), `404` (organização não encontrada), `400` (validação/JSON inválido), `422` (regras de negócio) e `500` genérico.
* `OpenApiConfig` (perfil `dev`) define título `Scheduler API`, versão `0.1.0-SNAPSHOT` e esquema Bearer JWT (`bearerAuth`). Swagger UI em `/swagger-ui.html` e OpenAPI JSON em `/v3/api-docs`, desabilitados por padrão nos demais perfis.
