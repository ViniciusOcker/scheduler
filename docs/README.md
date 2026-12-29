# Documentação Técnica — Scheduler

Índice da documentação do monorepo. Todo o conteúdo abaixo reflete o código atualmente implementado neste repositório.

## Documentos

* [Arquitetura do Monorepo](./arquitetura-monorepo.md) — visão geral da estrutura de pastas e responsabilidades.
* [Backend](./arquitetura-backend.md) — pacotes por domínio, segurança JWT/RBAC, regras do `SecurityConfig`, endpoints atuais, perfis H2/PostgreSQL e rotinas agendadas.
* [Frontend](./arquitetura-frontend.md) — React + TypeScript + Vite + SCSS, tema claro/escuro automático, rotas, guards, layouts, páginas implementadas e Dockerfile.
* [Infraestrutura](./infraestrutura.md) — Docker Compose de desenvolvimento, stack `infra-stab` (db, back, front) e Dockerfiles do backend/frontend.
* [ADRs](./adr/) — registros de decisões de arquitetura:
  * [ADR 0001 — Pacotes por domínio](./adr/0001-organizacao-pacotes-por-dominio.md)
  * [ADR 0002 — Nomenclatura em português](./adr/0002-convencao-nomenclatura-codigo.md)
  * [ADR 0003 — Estratégia de testes](./adr/0003-estrategia-testes-automatizados.md)
  * [ADR 0004 — Respostas de erro RFC 7807](./adr/0004-padronizacao-respostas-erro-rfc7807.md)
  * [ADR 0005 — Liquibase como ferramenta de migrações](./adr/0005-liquibase-como-ferramenta-de-migracoes.md)
