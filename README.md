# Scheduler

Sistema multi-tenant de gestão de agendamentos e disponibilidade operacional. A plataforma conecta clientes, recepção (secretaria) e gerência em um fluxo completo: desde a configuração de unidades, operações e escalas de atendentes até o agendamento, confirmação, atendimento e emissão de relatórios gerenciais.

---

## Principais Funcionalidades

- **Autenticação e Perfil:** Cadastro e acesso de usuários via e-mail e senha com sessões JWT stateless (janela de 4 horas / 14400s), papéis globais (`USUARIO`, `AUDITOR`, `OPERADOR`, `SYSADMIN`), validação de status da conta (`ATIVO`, `INATIVO`, `EXCLUIDO`) e respostas de erro padronizadas (RFC 7807 / `ProblemDetail`).
- **Gestão de Organizações (Multi-tenant):** Criação e administração de organizações com controle de papéis internos (`GERENCIA`, `SECRETARIA` e `ATENDENTE`), busca paginada e gestão detalhada de membros, transferência de posse e exclusão lógica com validação de senha, auditoria imutável de ações (`AuditoriaOrganizacao`), rotinas agendadas de inatividade/purga física (180 dias de inatividade + janela de 30 dias para restauração por `SYSADMIN`/`OPERADOR`) e fluxo de convites com validade de 7 dias.
- **Interface Web (React + TypeScript):** Login, cadastro, perfil (com autoedição de nome/sobrenome), gestão de organizações, membros, convites, auditoria e painel de administração global (usuários, organizações, punições e status do sistema), com tema Claro/Escuro/Sistema (padrão: sistema), e-mails mascarados por padrão e layout responsivo com drawer de navegação no mobile.
- **Sistema de Punições e Moderação:** Aplicação, revogação e perdão de sanções administrativas para usuários e organizações (`ADVERTENCIA`, `LIMITACAO` com restrição funcional específica, `BLOQUEIO_TEMPORARIO` com regra de 3 strikes para promoção automática e `BLOQUEIO_PERMANENTE`), contagem de strikes, enforcement de bloqueios (conta bloqueada e organização em modo somente leitura), cascata de bloqueio permanente do dono para suas organizações e histórico completo para auditoria.
- **Notificações:** Sistema genérico de notificações do usuário (sino no header com contador de não lidas), alimentado automaticamente por punições e perdões — usuários notificados sobre punições em suas contas; donos e gerência das organizações notificados sobre punições/perdões aplicados às organizações.
- **Documentação Interativa (OpenAPI / Swagger):** Interface Swagger UI disponível exclusivamente no perfil `dev`, já configurada com autenticação Bearer JWT.
- **Configuração Operacional (Gerência):**
  - Cadastro de unidades de atendimento e catálogo de operações (serviços).
  - Vinculação de atendentes às unidades, operações habilitadas e janelas de trabalho, gerando automaticamente a grade de disponibilidade para os clientes. *(Em planejamento)*
- **Agendamento (Cliente):** Consulta de horários disponíveis por unidade/operação, reserva de horário e cancelamento. *(Em planejamento)*
- **Operação de Recepção (Secretaria):** Confirmação de agendamentos pendentes e atualização do status do atendimento em tempo real (`em atendimento`, `realizado` ou `não compareceu`). *(Em planejamento)*
- **Relatórios Gerenciais:** Consolidação de indicadores operacionais por período: atendimentos realizados, não realizados, cancelamentos em cima da hora e agendamentos que ficaram em oscilação (sem desfecho registrado). *(Em planejamento)*

---

## Estrutura do Repositório

O projeto está organizado como um monorepo dividido entre servidor, interface web, documentação de decisões e infraestrutura local:

```text
scheduler/
├── backend/    # API REST em Java 25 com Spring Boot, Spring Security, JPA e H2 (dev/test) / PostgreSQL (docker)
├── frontend/   # Aplicação web cliente em React + TypeScript, Vite, SCSS e Dockerfile multi-stage (Nginx)
├── docs/       # Arquitetura técnica e ADRs (docs/adr/)
└── infra/      # Docker Compose para desenvolvimento local (back-dev/ e front-dev/) e stack completa (infra-stab/)

```

Documentação detalhada da arquitetura em [`docs/README.md`](./docs/README.md).

## CLI administrativa (gestão de `SYSADMIN`)

O backend inclui uma CLI administrativa: `SchedulerApplication.main` inspeciona os argumentos antes de iniciar o Spring e, quando há opção administrativa, sobe o contexto com `WebApplicationType.NONE` — **o servidor web não é iniciado e a porta 8080 não é vinculada** —, executa a ação, encerra o contexto de forma limpa e devolve o código de saída.

| Opção | Efeito |
|-------|--------|
| `-h`, `--help` | Imprime o guia de uso em `stdout` e encerra com código `0`, sem inicializar o Spring nem conectar ao banco |
| `--promote-admin=<email>` | Concede `PapelGlobal.SYSADMIN` ao usuário (idempotente) |
| `--demote-admin=<email>` | Revoga `PapelGlobal.SYSADMIN` do usuário (idempotente; alias: `--remove-admin=<email>`) |

Códigos de saída: `0` quando a ação é concluída (ou o usuário já estava no estado desejado) e `1` quando o usuário não existe, o e-mail é ausente/inválido, há comandos conflitantes ou falha na inicialização. O e-mail é normalizado (trim + minúsculas), usuários excluídos são ignorados e o papel base `USUARIO` nunca é removido. Sem opções administrativas, a subida normal da API permanece inalterada.

Localmente, usando o wrapper `backend/scripts/scheduler-cli.sh` (localiza o JAR em `target/` e o empacota caso não exista):

```bash
cd backend
./scripts/scheduler-cli.sh --help
./scripts/scheduler-cli.sh --promote-admin=admin@exemplo.com
./scripts/scheduler-cli.sh --demote-admin=admin@exemplo.com
```

Diretamente pelo JAR:

```bash
java -jar backend/target/scheduler-*.jar --promote-admin=admin@exemplo.com
```

Dentro da stack `infra-stab` (o wrapper é copiado para `/app/scheduler-cli.sh` na imagem do backend; a API em execução na porta 8080 não é afetada):

```bash
docker compose -f infra/infra-stab/docker-compose.yml exec back /app/scheduler-cli.sh --help
docker compose -f infra/infra-stab/docker-compose.yml exec back \
  /app/scheduler-cli.sh --promote-admin=admin@exemplo.com
docker compose -f infra/infra-stab/docker-compose.yml exec back \
  java -jar /app/app.jar --demote-admin=admin@exemplo.com
```

## Ciclo de vida de punições: revogar x perdoar x strikes

Punições podem ter dois desfechos administrativos distintos (ambos apenas para `LIMITACAO`, `BLOQUEIO_TEMPORARIO` e `BLOQUEIO_PERMANENTE`; **`ADVERTENCIA` não possui revogação nem perdão** — tentativas retornam `422`):

| Ação | Endpoint | Efeito | Conta como strike? |
|------|----------|--------|--------------------|
| **Revogar** | `POST /admin/punicoes/{id}/revogar` | Invalida a punição (ex.: aplicada por engano); status `REVOGADA` | **Não** |
| **Perdoar** | `POST /admin/punicoes/{id}/perdoar` (`motivoPerdao`) | Encerra o efeito ativo sem apagar a punição como erro; status `PERDOADA` | **Sim** |

**Strikes:** contam exclusivamente punições `LIMITACAO`, `BLOQUEIO_TEMPORARIO` ou `BLOQUEIO_PERMANENTE` **não revogadas** (advertências nunca contam; perdoadas continuam contando). A contagem é exposta junto ao histórico em `GET /usuarios/me/punicoes` e `GET /organizacoes/{organizacaoId}/punicoes` (campo `strikes`).

**Cascata de bloqueio permanente:** aplicar `BLOQUEIO_PERMANENTE` a um usuário aplica automaticamente `BLOQUEIO_PERMANENTE` a **todas as organizações que ele possui** (`dono`), com motivo referenciando o bloqueio do dono (changeset Liquibase V2 registra `perdoada_em`, `perdoada_por_id` e `motivo_perdao`).

## Enforcement de punições (backend)

- **Usuário bloqueado** (`BLOQUEIO_TEMPORARIO`/`BLOQUEIO_PERMANENTE` ativo/vigente): o filtro `FiltroBloqueioPunicoesFilter` (após o `JwtAuthFilter`) permite apenas login, `GET /usuarios/me` e `GET /usuarios/me/punicoes`; qualquer outro endpoint autenticado recebe `403` com `ProblemDetail` (`urn:scheduler:erro:conta-bloqueada`).
- **Organização bloqueada:** todas as mutações (`POST`/`PUT`/`PATCH`/`DELETE`) em `/organizacoes/{organizacaoId}/**` recebem `403` (`urn:scheduler:erro:organizacao-bloqueada`) — modo somente leitura; `GET` seguem liberados. Hook documentado no filtro paracancelamento de agendamentos quando o módulo de Agendamentos existir.
- **Organização com `LIMITACAO`:** as validações de domínio (`PunicaoService.validarRestricao`) rejeitam com `403` os endpoints cobertos por cada `RestricaoFuncional` (`ENVIAR_CONVITES` → envio de convites; `EDITAR_DADOS_ORGANIZACAO` → renomeação; `CRIAR_NOVOS_AGENDAMENTOS` → reserva para o módulo de agendamentos).

## Notificações

Sistema genérico (`notificacao/`, tabela `notificacoes` — Liquibase V3, FK para `usuarios` e índice `(usuario_id, criado_em)`). **Títulos e mensagens são sempre em português com acentuação correta e nunca expõem valores de ENUM crus** — os rótulos legíveis vêm de helpers centralizados nos próprios enums (`TipoPunicao.rotulo()`, `PapelOrganizacao.rotulo()`, `RestricaoFuncional.rotulo()`: `ADVERTENCIA` → `Advertência`, `GERENCIA` → `Gerência`, etc.).

Eventos emitidos automaticamente:

| Evento | Tipo | Destinatários |
|--------|------|---------------|
| Punição em usuário (`ADVERTENCIA`/`LIMITACAO`/`BLOQUEIO_*`) | `ADVERTENCIA`, `PUNICAO_LIMITACAO`, `PUNICAO_BLOQUEIO` | o próprio usuário |
| Perdão de punição | `PUNICAO_PERDOADA` | usuário; organização → dono + `GERENCIA` |
| Revogação de punição | `PUNICAO_REVOGADA` | usuário; organização → dono + `GERENCIA` |
| Punição em organização (não-bloqueio) | `PUNICAO_ORGANIZACAO` | dono + `GERENCIA` |
| **Bloqueio em organização** | `PUNICAO_ORGANIZACAO` | **todos os membros** (bloqueio exige ciência de todos os afetados) |
| Convite enviado a quem já tem conta | `CONVITE_RECEBIDO` | usuário convidado |
| Membro removido da organização | `MEMBRO_REMOVIDO` | o membro removido |
| Papel do membro alterado | `PAPEL_ALTERADO` | o membro afetado (papel antigo → novo, em rótulos legíveis) |
| Transferência de posse | `POSSE_TRANSFERIDA` | novo dono e dono anterior |
| Organização renomeada (dono ou admin) | `ORGANIZACAO_RENOMEADA` | todos os membros (exceto quem renomeou) |
| Organização excluída | `ORGANIZACAO_EXCLUIDA` | todos os membros (exceto o dono que excluiu) |
| Organização restaurada por admin | `ORGANIZACAO_RESTAURADA` | dono + `GERENCIA` |

`SISTEMA` fica reservado a avisos administrativos gerais.

Endpoints (sempre escopados ao usuário autenticado):

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/usuarios/me/notificacoes` | Lista recente + `naoLidas` (contador do sino) |
| `PATCH` | `/usuarios/me/notificacoes/{id}/ler` | Marca uma como lida (`404` se não pertencer ao usuário) |
| `PATCH` | `/usuarios/me/notificacoes/ler-todas` | Marca todas como lidas |

## Experiência de punições no frontend

- **Conta bloqueada:** com `BLOQUEIO_TEMPORARIO`/`BLOQUEIO_PERMANENTE` ativo, o `AppLayout` substitui dashboard/sidebar por uma tela exclusiva (tipo do bloqueio, motivo, expiração em pt-BR ou "por tempo indeterminado", botão **Sair**).
- **Banner de limitações:** banner dismissível no topo apenas para `LIMITACAO` ativas (advertências não aparecem no banner).
- **Sino de notificações:** no header, ao lado de **Sair**, com badge de não lidas, painel com "Já li" por item e "Marcar todas como lidas". Falhas de API são silenciosas.
- **Workers de segundo plano (sem F5):** `useNotificacoesWorker` e `useEstadoPunicaoWorker` (sobre o genérico `useWorkerPolling`) mantêm `GET /usuarios/me/notificacoes` e `GET /usuarios/me/punicoes` atualizados periodicamente (~20s) enquanto o usuário está autenticado **e** a aba está visível, com atualização imediata ao recuperar o foco/visibilidade. O badge do sino e a tela de conta bloqueada reagem sozinhos a punições supervinientes (bloqueio/perdão); timers e listeners são limpos no unmount/logout.
- **Abas "Punições":** `/punicoes` (conta do usuário) e `/organizacoes/:organizacaoId/punicoes` (organização) exibem o contador de **strikes** e o histórico completo com status `ATIVA`/`PERDOADA`/`REVOGADA`, datas e motivos de perdão/revogação.
- **Organização punida:** modal resume as punições ativas ao abrir a organização; `LIMITACAO` desabilita as ações correspondentes (ex.: enviar convites, editar dados); `BLOQUEIO_*` coloca a interface em modo somente leitura (consultas liberadas).
- **Administração (`/admin/punicoes`):** **Revogar** e **Perdoar** (com motivo inline) somente para `LIMITACAO`/`BLOQUEIO_*` ativas; advertências não oferecem nenhuma das duas ações.

---

## Perfil, privacidade, tema e responsividade

- **Autoedição de perfil:** `PATCH /usuarios/me` atualiza apenas **nome/sobrenome** (e-mail é a identidade de acesso e senha tem fluxo próprio); o escopo é sempre o principal da requisição. A `PerfilPage` expõe o formulário e, ao salvar, atualiza o `AuthContext` imediatamente (`atualizarUsuario`) — header e saudações refletem os novos dados sem F5.
- **E-mails mascarados (`EmailMascarado`):** por padrão exibem apenas os dois primeiros caracteres do local-part (`vi***@gmail.com`), com botão de olho para revelar/ocultar (`aria-label` "Mostrar e-mail"/"Ocultar e-mail"). Usado na `PerfilPage`, na listagem de usuários e de organizações (dono) e na página de membros.
- **Tema Claro/Escuro/Sistema:** seletor no header; a preferência (`scheduler:tema` em `localStorage`) é aplicada como `data-theme` no `<html>` por um script inline **antes do primeiro paint** (sem flash) e reativada a cada troca. `Sistema` (padrão) segue o `prefers-color-scheme`; `Claro`/`Escuro` forçam a paleta.
- **Responsividade (5 breakpoints):** `< 640px` mobile (drawer + hambúrguer no header); `640–1023px` tablet (drawer compacto + conteúdo de painel em 2 colunas); `1024–1279px` sidebar ~220px; `1280–1535px` sidebar ~250px; `≥ 1536px` conteúdo centralizado com largura máxima de 1280px. Abaixo de 1024px a sidebar vira drawer off-canvas com overlay (fecha ao navegar ou clicar fora).
- **Listagem de usuários administrativa:** tabela responsiva (`table-wrapper` com rolagem horizontal) com colunas Usuário (e-mail mascarado), Papéis Globais (badges com rótulos pt-BR), Status (rótulo), Datas e Ações (**Editar**, **Papéis** — somente `SYSADMIN` — e **Punições**, conforme o papel do administrador logado).

---

## Observabilidade e Auditoria

A plataforma expõe métricas, logs estruturados e auditoria via log como fundação de observabilidade (stack Prometheus + Loki + Grafana no `infra-stab`):

- **CheckSystem (três pilares):** o `GET /admin/sistema/check` (somente `SYSADMIN`) cobre **migrações/schema** (status Liquibase: total e último changeset, pendentes, travas de execução interrompida e checksum/drift via `Liquibase.validate()`), **integridade de dados** (varreduras leves: usuário sem papel base `USUARIO`, e-mail duplicado entre contas não excluídas, registros `EXCLUIDO` além da janela de purga de 30 dias, punição expirada ainda `ativa`, membros/convites/auditoria órfãos) e **estatísticas** da plataforma. Métricas de disponibilidade/latência/uptime foram removidas da UI (responsabilidade da stack de observabilidade).
- **Correção de integridade com dry-run:** `POST /admin/sistema/integridade/corrigir` — corpo `{"dryRun": true}` (padrão quando omitido) apenas diagnostica; `{"dryRun": false}` aplica apenas correções seguras (repõe papel base `USUARIO`, remove membros/convites órfãos). Anomalias informativas (e-mail duplicado, punição expirada, registros além do prazo, auditoria órfã) exigem decisão de negócio ou o job de ciclo de vida.
- **Manutenção manual (SYSADMIN):** `POST /admin/sistema/manutencao/usuarios` e `.../manutencao/organizacoes` disparam os jobs de ciclo de vida (inativação/exclusão lógica por 180 dias, purga física após 30 dias) e retornam o resumo processado. Os jobs agendados foram habilitados (`@EnableScheduling`) — antes os `@Scheduled` nunca executavam.
- **Métricas Prometheus:** Actuator + Micrometer expõem `/actuator/prometheus` (público para a rede de observabilidade; demais endpoints do Actuator exigem `SYSADMIN`), com gauges de domínio `scheduler_migracoes_aplicados/pendentes/falhas/checksum_incompativel/status` e `scheduler_integridade_contagem/status/anomalias{tipo}` (atualizados a cada verificação e periodicamente a cada 5 min). Nomes evitam o sufixo `_total` (reservado a contadores pela convenção do Micrometer/Prometheus).
- **Logs estruturados JSON (Loki):** `logback-spring.xml` emite JSON no console (e arquivo em `LOG_DIR` para o Promtail no `infra-stab`); o perfil `test` usa texto simples.
- **Auditoria via log (`AuditoriaLogService`):** todo evento crítico gera log estruturado com campos padronizados no MDC — `eventType`, `actorUuid`, `targetUuid`, `clientIp` (respeitando `X-Forwarded-For`/`X-Real-IP`/`ForwardedHeaderFilter`), `userAgent`, `sessionId` (HMAC do token — nunca o JWT cru) e e-mail anonimizado (`emailMascarado` + `emailHash`). Pontos instrumentados: **todo login** (sucesso e falha com motivo), registro, ações de organizações (toda ação da tabela de auditoria também vira log), punições (aplicar/revogar/perdoar/cascata), IAM administrativo, ciclo de vida e verificações de integridade/manutenção. Nenhum PII em texto plano nos logs.

---

## Como Executar o Ambiente Local

### 1. Backend (API REST)

Acesse a pasta `backend/` e execute a aplicação com o perfil `dev` (ativo por padrão). O perfil `dev` usa **H2 em memória** (`MODE=PostgreSQL`), portanto não exige banco externo:

```bash
cd backend
./mvnw spring-boot:run

```

Com o perfil `dev` ativo, ficam disponíveis:

* **Swagger UI:** `http://localhost:8080/swagger-ui.html`
* **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`
* **H2 Console:** `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:mem:scheduler_dev`, usuário `sa`, senha vazia)

*(Nos perfis `docker` e `test`, Swagger e H2 Console ficam desabilitados por padrão.)*

### 2. Banco de Dados PostgreSQL (Opcional / Perfis Docker)

Para usar PostgreSQL localmente, suba o container de desenvolvimento e execute o backend com o perfil `docker` (`SPRING_PROFILES_ACTIVE=docker`) e as variáveis `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` e `DB_PASSWORD`:

```bash
docker compose -f infra/back-dev/docker-compose.yml up -d
```

Para subir PostgreSQL + backend em container (perfil `docker`), use `infra/front-dev/docker-compose.yml`:

```bash
docker compose -f infra/front-dev/docker-compose.yml up -d
```

### 3. Stack Completa de Estabilidade (`infra/infra-stab`)

A stack `infra/infra-stab/docker-compose.yml` sobe **db** (PostgreSQL), **back** (buildado de `backend/Dockerfile`, perfil `docker`) e **front** (buildado de `frontend/Dockerfile` com Nginx e fallback SPA). Variáveis opcionais estão em `infra/infra-stab/.env.example`:

```bash
cp infra/infra-stab/.env.example infra/infra-stab/.env   # opcional
docker compose -f infra/infra-stab/docker-compose.yml up -d --build --force-recreate
docker compose -f infra/infra-stab/docker-compose.yml ps
```

* **Frontend:** `http://localhost:3000` (porta configurável por `FRONT_PORT`)
* **Backend:** `http://localhost:8080` (porta configurável por `BACK_PORT`)
* **PostgreSQL:** `localhost:5432` (porta configurável por `DB_PORT`)

### 4. Frontend (SPA)

Acesse a pasta `frontend/`, configure `VITE_API_URL` (veja `.env.example`, padrão `http://localhost:8080`) e inicie o Vite:

```bash
cd frontend
npm install
npm run dev

```

Outros comandos: `npm run build`, `npm run lint` e `npm test` (Vitest).

### 5. Testes e Cobertura

Os testes automatizados do backend executam com o perfil **`test`** (H2 em memória `MODE=PostgreSQL`; o Liquibase aplica o changelog baseline em um banco vazio e o Hibernate valida o schema com `ddl-auto=validate`); o `maven-surefire-plugin` ativa `spring.profiles.active=test` automaticamente. Para executar os testes unitários, testes de integração e gerar o relatório de cobertura (JaCoCo):

```bash
cd backend
./mvnw test
# Ou explicitamente: ./mvnw test -Dspring.profiles.active=test
# Relatório HTML disponível em: backend/target/site/jacoco/index.html

```

Para os testes do frontend:

```bash
cd frontend
npm test

```

## IAM embutido (temporário)

O IAM administrativo embutido para usuários e organizações é **temporário**: será substituído quando um serviço de autenticação dedicado e externo estiver pronto. Por isso a implementação é intencionalmente mínima — **não existem endpoints de exclusão** (nem de usuários, nem de organizações).

| Método | Rota | Acesso | Descrição |
|--------|------|--------|-----------|
| `POST` | `/admin/usuarios` | `SYSADMIN`, `OPERADOR` | Cria usuário (nome, sobrenome, e-mail, senha inicial e papéis iniciais opcionais; o papel base `USUARIO` é sempre incluído; e-mail duplicado → `409`) |
| `PATCH` | `/admin/usuarios/{id}` | `SYSADMIN`, `OPERADOR` | Atualiza apenas os dados básicos (nome/sobrenome); `404` se não existir |
| `PATCH` | `/admin/usuarios/{id}/papeis` | `SYSADMIN` | Gerencia papéis globais: o conjunto informado substitui os atuais, `USUARIO` é sempre mantido e os novos papéis valem nos próximos logins/tokens |
| `PATCH` | `/admin/organizacoes/{id}` | `SYSADMIN`, `OPERADOR` | Renomeia a organização (auditada como `NOME_ALTERADO`); `404` se não existir |

As listagens (`GET`) mantêm o acesso `SYSADMIN`/`OPERADOR`/`AUDITOR`. No frontend, `/admin/usuarios` ganha modais de criação, edição de dados e gestão de papéis (esta última visível apenas para `SYSADMIN`), e `/admin/organizacoes` ganha o modal de renomeação.

## Migrações de banco (Liquibase)

O schema do banco é gerenciado **exclusivamente pelo Liquibase** — o Hibernate roda com `ddl-auto: validate` em todos os perfis (`dev`, `test`, `docker`) e apenas confirma o alinhamento entidade × schema na inicialização.

* **Changelog mestre:** `backend/src/main/resources/db/changelog/db.changelog-master.yaml` (configurado em `spring.liquibase.change-log`).
* **Baseline V1:** `backend/src/main/resources/db/changelog/v1_baseline.yaml` — um changeset por tabela (`usuarios`, `usuario_papeis_globais`, `organizacoes`, `membros_organizacao`, `convites_organizacao`, `auditoria_organizacao`, `punicoes`), com SQL explícito portável entre PostgreSQL 17 e H2 (`MODE=PostgreSQL`): `UUID`, `TIMESTAMP WITH TIME ZONE` (para `Instant`), `BOOLEAN` e constraints nomeadas (`pk_*`, `fk_*`, `uk_*`, `idx_*`).
* **Regra do projeto (ADR 0005):** toda alteração em entidade/schema deve incluir um novo changeset em um novo arquivo de versão incluído pelo changelog mestre. Nunca reverter para `ddl-auto: update`/`create-drop`.
* Os testes (`LiquibaseBaselineIntegrationTest` e a CLI em banco novo) aplicam o baseline do zero em H2 vazio e verificam tabelas, changesets registrados, FKs, unique, índices e tipos.

### Bancos já populados (ex.: volume do `infra-stab`)

Bancos criados antes do Liquibase (schema gerado por `ddl-auto: update`) não possuem a tabela `DATABASECHANGELOG`; ao subir a nova versão, o baseline tentaria recriar tabelas existentes e falharia. Duas saídas:

1. **Resetar o volume (dev/staging descartável):**
   ```bash
   docker compose -f infra/infra-stab/docker-compose.yml down -v
   docker compose -f infra/infra-stab/docker-compose.yml up -d --build
   ```
   O Liquibase cria o schema do zero na primeira subida (os dados são perdidos).

2. **Baseline sem reset (`changelogSync`)** — marca o baseline como aplicado sem executar o DDL, preservando os dados. A partir da raiz do repositório, com a stack já criada (a rede do compose é `infra-stab_default`; confira em `docker network ls`):
   ```bash
   docker run --rm \
     --network infra-stab_default \
     -v "$PWD/backend/src/main/resources/db/changelog:/liquibase/changelog:ro" \
     -v "$PWD/backend/src/main/resources:/liquibase/resources:ro" \
     --entrypoint sh liquibase/liquibase:5.0.5 -c "
       lpm add postgresql --global >/dev/null 2>&1 &&
       liquibase --search-path=/liquibase/changelog,/liquibase/resources \
         changelogSync \
         --url=jdbc:postgresql://db:5432/scheduler_db \
         --username=postgres --password=postgres \
         --changelog-file=db.changelog-master.yaml
     "
   ```
   Depois, a aplicação sobe normalmente: o Liquibase não tem pendências e o `validate` confirma o schema. Procedimento completo (inclusive alternativa programática via JAR da aplicação) em [`docs/infraestrutura.md`](./docs/infraestrutura.md).

---

## Nota de Transparência sobre Desenvolvimento

Este projeto está sendo desenvolvido com o auxílio do **Google Gemini** como ferramenta de apoio e aceleração de produtividade — utilizado para gerar trechos de código repetitivo (*boilerplate*), acelerar a escrita inicial e ponderar alternativas técnicas durante o processo.

Toda a arquitetura, definição de escopo, regras de negócio e decisões finais são tomadas de forma humana, e **100% do código gerado ou sugerido passa por revisão, validação e ajustes manuais** antes de ser incorporado ao repositório.