# Arquitetura do Monorepo

O Scheduler é um monorepo com backend REST, SPA web, infraestrutura local e documentação técnica.

```text
scheduler/
├── backend/    # API REST (Java 25, Spring Boot 4.2.1, Spring Security, JPA/Hibernate, H2 em dev/test, PostgreSQL em docker)
├── frontend/   # SPA (React 19, TypeScript, Vite, SCSS) e Dockerfile multi-stage com Nginx
├── infra/      # Docker Compose para desenvolvimento local e stack completa infra-stab
└── docs/       # Arquitetura e ADRs
```

## Responsabilidades

| Diretório | Conteúdo |
|-----------|----------|
| `backend/` | API REST stateless com autenticação JWT, autorização por papéis globais e organização por domínio (`usuario`, `organizacao`, `punicao`, `sistema`, `comum`). Testes unitários e de integração em `src/test`; build Maven (`pom.xml`). |
| `frontend/` | Aplicação web com rotas protegidas, context de autenticação, cliente HTTP Axios, design system SCSS e páginas de conta, organizações, convites, membros, auditoria e administração global. Testes com Vitest + Testing Library. |
| `infra/` | `back-dev/docker-compose.yml` (somente PostgreSQL 17), `front-dev/docker-compose.yml` (PostgreSQL + backend em container) e `infra-stab/docker-compose.yml` (PostgreSQL + backend + frontend). |
| `docs/` | Esta documentação e os ADRs em `docs/adr/`. |

## Integração

* O frontend consome a API via `VITE_API_URL` (padrão `http://localhost:8080`) e envia o token JWT no header `Authorization: Bearer <token>`.
* O backend expõe CORS configurável por `security.cors.allowed-origins` (padrão `http://localhost:5173`, origem do Vite).
* O banco relacional é H2 em memória (`MODE=PostgreSQL`) nos perfis `dev` (padrão) e `test`, e PostgreSQL nos perfis `docker`/containerizado (`infra/*` e `infra/infra-stab`).
