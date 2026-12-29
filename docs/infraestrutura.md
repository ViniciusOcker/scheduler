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

Stack completa de estabilidade/staging com 3 serviços:

* **`db`:** PostgreSQL 17 Alpine (`scheduler-postgres-stab`) com banco, usuário e senha configuráveis, volume persistente `scheduler_pgdata_stab`, healthcheck `pg_isready` e porta `${DB_PORT:-5432}`.
* **`back`:** buildado de `../../backend` (`backend/Dockerfile`), perfil padrão `docker` (`SPRING_PROFILES_ACTIVE=docker`), depende do `db` saudável, conecta via `DB_HOST=db` e expõe `${BACK_PORT:-8080}:8080`.
* **`front`:** buildado de `../../frontend` (`frontend/Dockerfile`) com argumento de build `VITE_API_URL`, depende de `back` e expõe `${FRONT_PORT:-3000}:80` via Nginx com fallback SPA.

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

Variáveis disponíveis em `infra/infra-stab/.env.example` (`DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_PORT`, `BACK_PORT`, `FRONT_PORT`, `VITE_API_URL`, `CORS_ALLOWED_ORIGINS`, `JWT_SECRET`, `SPRING_PROFILES_ACTIVE`). Copie para `.env` antes de subir, se necessário:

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

| Perfil | Banco | DDL | Swagger/OpenAPI | H2 Console |
|--------|-------|-----|------------------|------------|
| `dev` (padrão) | H2 em memória (`scheduler_dev`, `MODE=PostgreSQL`) | `update` | habilitado (`/swagger-ui.html`, `/v3/api-docs`) | habilitado (`/h2-console`) |
| `docker` | PostgreSQL via variáveis de ambiente (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`) | `update` | desabilitado | desabilitado |
| `test` | H2 em memória (`scheduler_test`, `MODE=PostgreSQL`) | `create-drop` | desabilitado | desabilitado |

O perfil `test` é ativado automaticamente nos testes automatizados via `maven-surefire-plugin` (`spring.profiles.active=test`) e também existe em `application-test.yaml`. JWT configurado em `application.yaml` (`security.jwt.secret-key` via `JWT_SECRET`, expiração de 14400s) e CORS via `CORS_ALLOWED_ORIGINS`.
