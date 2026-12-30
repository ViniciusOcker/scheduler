# Infraestrutura

`infra/` contém arquivos Docker Compose para desenvolvimento local e para a stack de estabilidade (`infra-stab`); os Dockerfiles ficam em `backend/Dockerfile` e `frontend/Dockerfile`.

## `infra/back-dev/docker-compose.yml`

Sobe apenas o banco de dados para desenvolvimento local do backend:

* **PostgreSQL 17 Alpine** (`postgres:17-alpine`), container `scheduler-postgres-dev`.
* Banco `scheduler_db`, usuário `postgres`, senha `postgres`.
* Porta `5432:5432`, volume persistente `scheduler_pgdata_dev` e healthcheck `pg_isready`.

Uso a partir da raiz do repositório:

```bash
docker compose -f infra/back-dev/docker-compose.yml up -d
```

## `infra/front-dev/docker-compose.yml`

Sobe banco + backend containerizado para apoiar o desenvolvimento do frontend:

* **PostgreSQL 17 Alpine** (`scheduler-postgres-frontdev`) com volume `scheduler_pgdata_frontdev` e healthcheck.
* **Backend** buildado de `../../backend` usando `backend/Dockerfile`, perfil Spring `docker` (`SPRING_PROFILES_ACTIVE=docker`), aguardando o PostgreSQL ficar saudável.
* Variáveis: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` (fallback com chave de desenvolvimento), `CORS_ALLOWED_ORIGINS` (padrão `http://localhost:5173`).
* Porta `8080:8080` exposta.

```bash
docker compose -f infra/front-dev/docker-compose.yml up -d
```

## `infra/infra-stab/docker-compose.yml`

Stack completa de estabilidade/staging com 7 serviços (aplicação + observabilidade):

* **`db`:** PostgreSQL 17 Alpine (`scheduler-postgres-stab`) com banco, usuário e senha configuráveis, volume persistente `scheduler_pgdata_stab`, healthcheck `pg_isready` e porta `${DB_PORT:-5432}`.
* **`back`:** buildado de `../../backend` (`backend/Dockerfile`), perfil padrão `docker` (`SPRING_PROFILES_ACTIVE=docker`), depende do `db` saudável, conecta via `DB_HOST=db` e expõe `${BACK_PORT:-8080}:8080`. Grava logs estruturados JSON em `LOG_DIR=/var/log/scheduler` (volume `scheduler_backend_logs`, compartilhado com o Promtail) e aceita `AUDIT_HMAC_SECRET` (segredo HMAC da auditoria via log).
* **`front`:** buildado de `../../frontend` (`frontend/Dockerfile`) com argumento de build `VITE_API_URL`, depende de `back` e expõe `${FRONT_PORT:-3000}:80` via Nginx com fallback SPA.

### Observabilidade (Prometheus + Loki + Promtail + Grafana)

* **`prometheus`** (`prom/prometheus:v3.2.1`, porta `${PROMETHEUS_PORT:-9090}`): scrape de `http://back:8080/actuator/prometheus` a cada 15s (config em `infra/infra-stab/prometheus/prometheus.yml`), retenção TSDB de 15 dias. O endpoint `/actuator/prometheus` é público no `SecurityConfig` para a rede de observabilidade — em produção, restrinja por rede/proxy.
* **`loki`** (`grafana/loki:3.5.0`, porta `${LOKI_PORT:-3100}`): armazenamento local (TSDB/filesystem), retenção de 7 dias (`infra/infra-stab/loki/loki-config.yml`).
* **`promtail`** (`grafana/promtail:3.5.0`): coleta os JSONs do backend pelo volume compartilhado `scheduler_backend_logs` (`/var/log/scheduler/*.log`), extrai os campos da auditoria via estágio JSON e promote `eventType`/`level` a labels (`infra/infra-stab/promtail/promtail-config.yml`).
* **`grafana`** (`grafana/grafana:12.1.0`, porta `${GRAFANA_PORT:-3001}`): provisioning automático de datasources (Prometheus `prometheus-scheduler`, Loki `loki-scheduler`) e dashboards na pasta **Scheduler** (`infra/infra-stab/grafana/provisioning/` + `infra/infra-stab/grafana/dashboards/`):
  * **Métricas** (`metricas-scheduler.json`): status/total/pendências de migrações, anomalias de integridade por tipo, memória heap e CPU da JVM, requisições HTTP por endpoint.
  * **Logs de auditoria** (`logs-auditoria.json`): trilha completa (filtros por `eventType`, `actorUuid`, `targetUuid`), tentativas de login (sucesso/falha com motivo), ações críticas de organizações e ações administrativas/SYSADMIN (IAM, punições, manutenção, integridade, ciclo de vida).
  * Staging: admin `admin`/`admin` (configurável via `GRAFANA_USER`/`GRAFANA_PASSWORD`) e leitura anônima habilitada (remover em produção).

Dentro de `infra-stab`, gerencie o papel `SYSADMIN` de usuários existentes pela CLI administrativa. A aplicação detecta as opções em `SchedulerApplication.main` e sobe o contexto com `WebApplicationType.NONE` — sem iniciar o servidor web nem vincular a porta 8080 —, então os comandos podem ser executados com a API já rodando no contêiner:

```bash
# guia de uso (não inicializa o Spring nem conecta ao banco; código de saída 0)
docker compose -f infra/infra-stab/docker-compose.yml exec back /app/scheduler-cli.sh --help

# conceder / revogar SYSADMIN (idempotentes; código 1 se o usuário não existir)
docker compose -f infra/infra-stab/docker-compose.yml exec back \
  /app/scheduler-cli.sh --promote-admin=admin@exemplo.com
docker compose -f infra/infra-stab/docker-compose.yml exec back \
  /app/scheduler-cli.sh --demote-admin=admin@exemplo.com   # alias: --remove-admin
```

O e-mail é normalizado (trim + minúsculas) e usuários excluídos são ignorados. Sem opções administrativas, o backend inicia normalmente com o perfil `docker`.

Variáveis disponíveis em `infra/infra-stab/.env.example` (`DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_PORT`, `BACK_PORT`, `FRONT_PORT`, `VITE_API_URL`, `CORS_ALLOWED_ORIGINS`, `JWT_SECRET`, `SPRING_PROFILES_ACTIVE`, `AUDIT_HMAC_SECRET`, `PROMETHEUS_PORT`, `LOKI_PORT`, `GRAFANA_PORT`, `GRAFANA_USER`, `GRAFANA_PASSWORD`). Copie para `.env` antes de subir, se necessário:

```bash
cp infra/infra-stab/.env.example infra/infra-stab/.env
docker compose -f infra/infra-stab/docker-compose.yml up -d --build --force-recreate
docker compose -f infra/infra-stab/docker-compose.yml ps
```

## `backend/Dockerfile`

Build multi-stage:

1. **Build:** `eclipse-temurin:25-jdk-alpine`, Maven wrapper com cache de dependências (`dependency:go-offline`) e `./mvnw clean package -DskipTests`.
2. **Runtime:** `eclipse-temurin:25-jre-alpine`, usuário não-root `spring`, `ENV SPRING_PROFILES_ACTIVE=docker` (perfil PostgreSQL por variáveis de ambiente, sobrescrevível em runtime), cópia do JAR (`/app/app.jar`) e do wrapper da CLI administrativa (`/app/scheduler-cli.sh`, originado de `backend/scripts/scheduler-cli.sh`), execução via `java -jar app.jar`, expondo a porta `8080`.

## `frontend/Dockerfile`

Build multi-stage:

1. **Build:** `node:24-alpine`, `npm ci` e `npm run build` (Vite) com `VITE_API_URL` recebido como build arg (padrão `http://localhost:8080`).
2. **Runtime:** `nginx:1.27-alpine`, `nginx.conf` com fallback SPA (`try_files $uri $uri/ /index.html`) e cache imutável para `/assets/`, estáticos copiados de `frontend/dist`, expondo a porta `80`.

## Perfis de configuração do backend

| Perfil | Banco | Schema (Liquibase + Hibernate) | Swagger/OpenAPI | H2 Console |
|--------|-------|--------------------------------|------------------|------------|
| `dev` (padrão) | H2 em memória (`scheduler_dev`, `MODE=PostgreSQL`) | changelog aplicado na subida; `ddl-auto=validate` | habilitado (`/swagger-ui.html`, `/v3/api-docs`) | habilitado (`/h2-console`) |
| `docker` | PostgreSQL via variáveis de ambiente (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`) | changelog aplicado na subida; `ddl-auto=validate` | desabilitado | desabilitado |
| `test` | H2 em memória (`scheduler_test`, `MODE=PostgreSQL`) | changelog aplicado do zero por execução de testes; `ddl-auto=validate` | desabilitado | desabilitado |

O schema é gerenciado exclusivamente pelo Liquibase (changelog mestre em `backend/src/main/resources/db/changelog/db.changelog-master.yaml`, baseline V1 em `v1_baseline.yaml`); o Hibernate apenas valida entidade × schema (`ddl-auto=validate`) e nunca cria/altera tabelas — ver ADR 0005. O perfil `test` é ativado automaticamente nos testes automatizados via `maven-surefire-plugin` (`spring.profiles.active=test`) e também existe em `application-test.yaml`. JWT configurado em `application.yaml` (`security.jwt.secret-key` via `JWT_SECRET`, expiração de 14400s) e CORS via `CORS_ALLOWED_ORIGINS`.

### Bancos existentes do `infra-stab` (migração para o Liquibase)

O volume `scheduler_pgdata_stab` de instalações antigas contém schema criado por `ddl-auto: update` e **sem** a tabela `DATABASECHANGELOG`. Ao subir a versão com Liquibase, o baseline tentaria recriar tabelas existentes. Opções:

* **Resetar o volume (dados descartáveis):** `docker compose -f infra/infra-stab/docker-compose.yml down -v && docker compose -f infra/infra-stab/docker-compose.yml up -d --build` — o baseline é aplicado do zero na primeira subida.
* **Preservar os dados (`changelogSync`):** marcar o baseline como aplicado sem executar DDL (as tabelas existentes, geradas pelo `ddl-auto: update` a partir das mesmas entidades, passam a ser reconhecidas pelo Liquibase). A partir da raiz do repositório, usando a imagem oficial do Liquibase na rede do compose (`infra-stab_default`; confira o nome em `docker network ls`):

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

  Observações sobre a Liquibase 5 (CLI separada do `liquibase-core` Maven): o driver JDBC é instalado em runtime via `lpm add postgresql --global`; `--search-path` aceita múltiplas entradas separadas por vírgula (a primeira resolve o changelog raiz relativo, as seguintes resolvem os `include` com prefixo `db/changelog/...`); caminhos absolutos fora do diretório padrão de changelog são rejeitados — por isso os mounts em `/liquibase/changelog` e `/liquibase/resources`.

  **Alternativa programática** (sem imagem externa, usando as libs do próprio JAR da aplicação — o JAR embute `liquibase-core` e o driver PostgreSQL):

  ```bash
  cd backend && ./mvnw -q package -DskipTests
  mkdir -p /tmp/scheduler-lb && (cd target && unzip -q -o scheduler-*.jar 'BOOT-INF/*' -d /tmp/scheduler-lb)
  ```

  ```java
  // /tmp/ChangelogSync.java — executa com:
  // java -cp "/tmp/scheduler-lb/BOOT-INF/classes:/tmp/scheduler-lb/BOOT-INF/lib/*" \
  //   /tmp/ChangelogSync.java jdbc:postgresql://localhost:5432/scheduler_db postgres postgres \
  //   db/changelog/db.changelog-master.yaml
  import liquibase.Contexts;
  import liquibase.LabelExpression;
  import liquibase.Liquibase;
  import liquibase.database.Database;
  import liquibase.database.DatabaseFactory;
  import liquibase.database.jvm.JdbcConnection;
  import liquibase.resource.ClassLoaderResourceAccessor;
  import java.sql.DriverManager;

  public class ChangelogSync {
      public static void main(String[] args) throws Exception {
          try (var c = DriverManager.getConnection(args[0], args[1], args[2])) {
              Database db = DatabaseFactory.getInstance()
                      .findCorrectDatabaseImplementation(new JdbcConnection(c));
              try (Liquibase lb = new Liquibase(args[3], new ClassLoaderResourceAccessor(), db)) {
                  lb.changeLogSync(new Contexts(), new LabelExpression());
              }
          }
          System.out.println("[changelogSync] baseline marcado como aplicado");
      }
  }
  ```

  Em seguida `docker compose up -d --build --force-recreate`: o Liquibase não tem pendências e o `validate` confirma o schema existente.
