# Scheduler — Agent Guidelines

This repository is a full-stack monorepo for the **Scheduler** application (user, organization, invitation, punishment/moderation, and global administration management).

## Monorepo Structure

```text
scheduler/
├── backend/    # REST API (Spring Boot, JPA/Hibernate, PostgreSQL, JWT Auth, RBAC)
├── frontend/   # SPA (React, TypeScript, Vite, SCSS custom design system)
├── infra/      # Infrastructure and container configuration (Docker / Compose)
├── docs/       # Architecture documentation, OpenAPI specs, and technical guides
└── README.md   # Project overview, setup, and usage instructions

```

## Core Architecture & Conventions

* **Language in Codebase**: Domain models, endpoints, DTOs, and UI copy follow Portuguese (`usuario`, `organizacao`, `membro`, `convite`, `punicao`, `auditoria`, `sistema`). Keep naming consistent with existing code.
* **Documentation & Configuration**: Write agent instructions and technical architecture docs clearly and concisely.
* **Backend (`backend/`)**:
* Spring Boot REST API with JWT authentication and stateless Spring Security (`SecurityConfig`).
* PostgreSQL database with JPA/Hibernate repositories.
* Global roles (`PapelGlobal`): `USUARIO`, `OPERADOR`, `AUDITOR`, `SYSADMIN`.
* Organization roles (`PapelOrganizacao`): `GERENCIA`, `SECRETARIA`, `ATENDENTE` (plus owner flag `ehDono`).
* Watch out for PostgreSQL `LIKE` filters with nullable `String` parameters: always use `CAST(:param AS string)` in JPQL queries.


* **Frontend (`frontend/`)**:
* React + TypeScript + Vite + SCSS using CSS Custom Properties supporting automatic light/dark mode (`prefers-color-scheme`).
* Role-based layouts and route guards (`RotaPrivada`, `RotaPublica`, `RotaAdmin`, `AppLayout`, `OrganizacaoLayout`).
* Keep frontend types strictly aligned with backend DTOs (e.g., `MembroOrganizacaoResponse.usuarioId`, `StatusUsuario = 'ATIVO' | 'INATIVO' | 'EXCLUIDO'`).



## Mandatory Engineering Workflow

For every feature, refactor, or bug fix:

1. **Always update documentation**:
* Update relevant files under `docs/` to reflect architecture, endpoints, security rules, or data model changes.
* Update the root `README.md` whenever setup steps, structure, features, or commands change.


2. **Always write and run tests**:
* Create and execute **unit tests** and **integration tests** for the affected layer (backend and/or frontend).
* Never consider a task complete until tests pass.


3. **Preserve security boundaries**:
* Global role authorization should be centralized in `SecurityConfig` rather than scattered across services/controllers.
* When ordering Spring Security matchers, always place more specific rules (e.g., `POST /admin/organizacoes/*/restaurar`) before wildcard rules (e.g., `/admin/organizacoes/**`).


4. **Minimal, focused changes**:
* Follow existing project patterns, naming conventions, and error handling (`GlobalExceptionHandler` / `extrairErroApi`).
* Do not introduce unrequested dependencies or breaking API changes without documenting them.

5. **Git workflow**:
   - Never commit directly to `main`. Always branch from `develop` (creating `develop` from `main` if it does not exist), validate changes with `/docs-and-test`, commit, and merge back into `develop`.