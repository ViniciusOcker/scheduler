# ADR 0005: Liquibase como Ferramenta Obrigatória de Migrações de Banco

* **Status:** Aceito
* **Data:** 2026-12-29

## Contexto
O schema do backend era gerado implicitamente pelo Hibernate (`ddl-auto: update` nos perfis `dev`/`docker` e `create-drop` no `test`). Esse modelo tem limitações relevantes:

1. **Histórico inexistente:** não há trilha versionada das alterações de schema — cada ambiente (dev, test, `infra-stab`) evolui de forma independente e não auditável.
2. **`ddl-auto: update` é unidirecional e perigoso:** nunca remove/ajusta colunas e pode aplicar DDL inesperado em produção; dois contextos simultâneos (API + CLI) podem competir por DDL.
3. **Paridade entre bancos:** o projeto roda H2 (`MODE=PostgreSQL`) em `dev`/`test` e PostgreSQL 17 em `docker`; a geração implícita do Hibernate não garante DDL portável nem constraints nomeadas estáveis.
4. **Bancos já populados:** o volume do `infra-stab` já contém schema legado sem controle de versões.

## Decisão
Adotar o **Liquibase** (`spring-boot-starter-liquibase`) como **única fonte de verdade do schema**:

* Changelog mestre em `backend/src/main/resources/db/changelog/db.changelog-master.yaml`, configurado via `spring.liquibase.change-log` no `application.yaml` base (todos os perfis).
* Baseline V1 (`v1_baseline.yaml`) com um changeset por tabela, SQL explícito e portável entre PostgreSQL 17 e H2 (`MODE=PostgreSQL`): tipos nativos `UUID`, `TIMESTAMP WITH TIME ZONE` (para `Instant`) e `BOOLEAN`; constraints nomeadas (`pk_*`, `fk_*`, `uk_*`) e índices (`idx_*`) idênticos aos declarados nas entidades.
* Hibernate passa a rodar com **`ddl-auto: validate` em todos os perfis**: ele apenas confirma o alinhamento entidade × schema na inicialização (falha rápida em divergência) e nunca cria/altera tabelas.
* **Regra permanente:** toda alteração em entidade/schema deve incluir um novo changeset em arquivo de versão próprio, incluído pelo changelog mestre. É proibido reverter para `ddl-auto: update`/`create-drop`.
* Bancos legados (sem `DATABASECHANGELOG`) são absorvidos via reset de volume (dev/staging) ou `changelogSync` (preserva dados) — procedimento documentado em `docs/infraestrutura.md` e no `README.md`.

## Consequências
### Positivas
* **Schema versionado, auditável e reproduzível:** cada mudança de schema vira um changeset com autor, checksum e histórico em `DATABASECHANGELOG`; ambientes novos sobem do zero de forma idêntica.
* **Falha rápida em divergência:** o `validate` do Hibernate impede que uma entidade seja alterada sem o changeset correspondente (o contexto não sobe).
* **Paridade dev/test/prod:** o mesmo changelog SQL roda em H2 e PostgreSQL; testes de integração (`LiquibaseBaselineIntegrationTest`) cobrem baseline do zero, constraints e tipos.
* **CLI segura:** o modo CLI (`WebApplicationType.NONE`) compartilha o mesmo mecanismo de migração de forma idempotente (changesets já aplicados são ignorados), sem risco de DDL concorrente com a API.

### Negativas / Trade-offs
* **Passo obrigatório a mais:** mudanças de entidade exigem escrever SQL de migração (mitigado pelo baseline gerado a partir das entidades e pela validação automática em testes).
* **Bancos legados exigem ação única:** a primeira subida em banco antigo requer `changelogSync` ou reset de volume (documentado).
* **Curva de aprendizado:** a equipe precisa dominar changesets Liquibase (YAML + SQL) em vez de depender do `ddl-auto`.