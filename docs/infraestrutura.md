# Infraestrutura

`infra/` contém arquivos Docker Compose para desenvolvimento local; o build da imagem do backend está em `backend/Dockerfile`.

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

## `backend/Dockerfile`

Build multi-stage:

1. **Build:** `eclipse-temurin:25-jdk-alpine`, Maven wrapper com cache de dependências (`dependency:go-offline`) e `./mvnw clean package -DskipTests`.
2. **Runtime:** `eclipse-temurin:25-jre-alpine`, usuário não-root `spring`, cópia do JAR e execução via `java -jar app.jar`, expondo a porta `8080`.

## Perfis de configuração do backend

| Perfil | Banco | DDL | Swagger/OpenAPI |
|--------|-------|-----|------------------|
| `dev` (padrão) | PostgreSQL local (`localhost:5432/scheduler_db`) | `update` | habilitado (`/swagger-ui.html`, `/v3/api-docs`) |
| `docker` | PostgreSQL via variáveis de ambiente | `update` | desabilitado |
| `test` | H2 em memória (`MODE=PostgreSQL`) | `create-drop` | desabilitado |

JWT configurado em `application.yaml` (`security.jwt.secret-key` via `JWT_SECRET`, expiração de 14400s) e CORS via `CORS_ALLOWED_ORIGINS`.
