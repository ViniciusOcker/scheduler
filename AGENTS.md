# Scheduler — Agent Guidelines

This repository is a full-stack monorepo for the **Scheduler** application (user, organization, invitation, punishment/moderation, and global administration management).

## Monorepo Structure

```text
scheduler/
├── backend/            # REST API (Spring Boot, JPA/Hibernate, PostgreSQL/H2, JWT Auth, RBAC)
├── frontend/           # SPA (React, TypeScript, Vite, SCSS custom design system)
├── infra/              # Infrastructure and container configuration
│   └── infra-stab/     # Stability/staging Docker Compose stack (db, back, front)
├── docs/               # Architecture documentation, OpenAPI specs, and technical guides
└── README.md           # Project overview, setup, and usage instructions

```

## Core Architecture & Conventions

* **Language in Codebase**: Domain models, endpoints, DTOs, and UI copy follow Portuguese (`usuario`, `organizacao`, `membro`, `convite`, `punicao`, `auditoria`, `sistema`). Keep naming consistent with existing code.
* **Documentation & Configuration**: Write agent instructions and technical architecture docs clearly and concisely.
* **Backend (`backend/`)**:
* Spring Boot REST API with JWT authentication and stateless Spring Security (`SecurityConfig`).
* Profiles: `dev` uses **H2**, `test` is used for automated test execution, and containerized/Dockerfile runs activate the appropriate backend profile (`SPRING_PROFILES_ACTIVE`).
* PostgreSQL database (containerized/stab/prod) with JPA/Hibernate repositories.
* **Database schema migrations are managed exclusively by Liquibase** (`spring-boot-starter-liquibase`, changelogs in `backend/src/main/resources/db/changelog/`, master: `db.changelog-master.yaml`). Hibernate runs with `ddl-auto: validate` on every profile and must never recreate the schema. **Rule: every entity/schema change must include a new Liquibase changeset (new version file included by the master changelog); never revert to `ddl-auto: update`/`create-drop`.** Changesets must stay compatible with PostgreSQL 17 and H2 (`MODE=PostgreSQL`): use `UUID`, `TIMESTAMP WITH TIME ZONE` (for `Instant`) and `BOOLEAN` native types, and explicit constraint/index names (`pk_*`, `fk_*`, `uk_*`, `idx_*`).
* Global roles (`PapelGlobal`): `USUARIO`, `OPERADOR`, `AUDITOR`, `SYSADMIN`.
* Organization roles (`PapelOrganizacao`): `GERENCIA`, `SECRETARIA`, `ATENDENTE` (plus owner flag `ehDono`).
* Watch out for PostgreSQL `LIKE` filters with nullable `String` parameters: always use `CAST(:param AS string)` in JPQL queries.
* **Punishment lifecycle:** `ADVERTENCIA` has no revoke/pardon step (422 on attempts); `LIMITACAO`/`BLOQUEIO_*` support both `revogar` (invalidates, stops counting as strike) and `perdoar` (ends the active effect, keeps counting as strike). Strikes = non-revoked `LIMITACAO`/`BLOQUEIO_*` only. `BLOQUEIO_PERMANENTE` on a user cascades to every organization they own.
* **Enforcement:** `FiltroBloqueioPunicoesFilter` (after `JwtAuthFilter` in `SecurityConfig`) centrally blocks users with active `BLOQUEIO_*` (only login, `GET /usuarios/me`, `GET /usuarios/me/punicoes` allowed) and puts blocked organizations in read-only mode (all `/organizacoes/{id}/**` mutations → 403). Functional restrictions (`LIMITACAO`) stay in the domain (`PunicaoService.validarRestricao`).
* **Notifications:** schema changes to `notificacoes` (or new emitters) must go through Liquibase; punishments/pardons emit notifications via `NotificacaoService` (user punishments → the user; organization punishments → owner + `GERENCIA` members).


* **Frontend (`frontend/`)**:
* React + TypeScript + Vite + SCSS using CSS Custom Properties supporting automatic light/dark mode (`prefers-color-scheme`).
* Role-based layouts and route guards (`RotaPrivada`, `RotaPublica`, `RotaAdmin`, `AppLayout`, `OrganizacaoLayout`).
* Keep frontend types strictly aligned with backend DTOs (e.g., `MembroOrganizacaoResponse.usuarioId`, `StatusUsuario = 'ATIVO' | 'INATIVO' | 'EXCLUIDO'`).



## Mandatory Engineering Workflow

For every feature, refactor, or bug fix:

1. **Always update documentation**:
* Update relevant files under `docs/` to reflect architecture, endpoints, security rules, Spring profiles, infrastructure, or data model changes.
* Update the root `README.md` whenever setup steps, structure, features, or commands change.


2. **Always write and run tests (`/docs-and-test`)**:
* Always run backend tests with the **`test` profile**.
* Elaborate **unit tests**, **integration tests**, and **system tests** (majority unit tests; integration and system tests focused on critical flows).
* Cover both **happy paths** and **error cases**.
* Target **> 80% code coverage** focused on critical parts of the codebase.
* Never consider a task complete until tests pass.
* Schema changes require a Liquibase changeset plus a green `ddl-auto: validate` startup (the `test` profile applies the changelog to an empty H2 and Hibernate validates entity-to-schema alignment at context startup).


3. **Preserve security boundaries**:
* Global role authorization should be centralized in `SecurityConfig` rather than scattered across services/controllers.
* When ordering Spring Security matchers, always place more specific rules (e.g., `POST /admin/organizacoes/*/restaurar`) before wildcard rules (e.g., `/admin/organizacoes/**`).


4. **Git workflow (`/git-flow`)**:
* Never commit directly to `main`. Always branch from `develop` (creating `develop` from `main` if it does not exist), validate changes with `/docs-and-test`, commit, and merge back into `develop`.


5. **Infrastructure rebuild (`/infra-stab`)**:
* When modifying `backend/`, `frontend/`, Dockerfiles, or Compose configs affecting the full stack, always rebuild and restart the `infra/infra-stab` environment (`db`, `back`, `front`) using `--build`.


6. **Minimal, focused changes**:
* Follow existing project patterns, naming conventions, and error handling (`GlobalExceptionHandler` / `extrairErroApi`).
* Do not introduce unrequested dependencies or breaking API changes without documenting them.
