# Scheduler

Sistema multi-tenant de gestão de agendamentos e disponibilidade operacional. A plataforma conecta clientes, recepção (secretaria) e gerência em um fluxo completo: desde a configuração de unidades, operações e escalas de atendentes até o agendamento, confirmação, atendimento e emissão de relatórios gerenciais.

---

## Principais Funcionalidades

- **Autenticação e Perfil:** Cadastro e acesso de usuários via e-mail e senha com sessões JWT stateless (janela de 4 horas / 14400s), papéis globais (`USUARIO`, `AUDITOR`, `OPERADOR`, `SYSADMIN`), validação de status da conta (`ATIVO`, `EXCLUIDO`) e respostas de erro padronizadas (RFC 7807 / `ProblemDetail`).
- **Gestão de Organizações (Multi-tenant):** Criação e administração de organizações com controle de papéis internos (`GERENCIA`, `SECRETARIA` e `ATENDENTE`), transferência de posse e exclusão lógica com validação de senha, auditoria imutável de ações (`AuditoriaOrganizacao`), rotina agendada de inatividade/purga física (180 dias de inatividade + janela de 30 dias para restauração por `SYSADMIN`/`OPERADOR`) e fluxo de convites com validade de 7 dias. *(Em evolução: endpoints de busca paginada e gestão detalhada de membros)*
- **Sistema de Punições e Moderação:** Aplicação e revogação de sanções administrativas para usuários e organizações (`ADVERTENCIA`, `LIMITACAO` com restrição funcional específica, `BLOQUEIO_TEMPORARIO` com regra de 3 strikes para promoção automática e `BLOQUEIO_PERMANENTE`), além de histórico completo para auditoria.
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
├── backend/    # API REST desenvolvida em Java 25 com Spring Boot, Spring Security, JPA e PostgreSQL
├── frontend/   # Aplicação web cliente desenvolvida em React com TypeScript (em inicialização)
├── docs/
│   └── adr/    # Architecture Decision Records (registros de decisões técnicas do projeto)
└── infra/      # Arquivos de infraestrutura e Docker Compose para ambiente de desenvolvimento

```

---

## Como Executar o Ambiente Local

### 1. Banco de Dados (Desenvolvimento)

Na raiz do repositório, suba o container do PostgreSQL utilizando o Docker Compose:

```bash
docker compose -f infra/dev/docker-compose.yml up -d

```

### 2. Backend (API REST)

Acesse a pasta `backend/` e execute a aplicação com o perfil `dev` (ativo por padrão):

```bash
cd backend
./mvnw spring-boot:run

```

Com o perfil `dev` ativo, a documentação da API fica disponível em:

* **Swagger UI:** `http://localhost:8080/swagger-ui.html`
* **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

*(Nos perfis `docker` e `test`, o Swagger é desabilitado por padrão.)*

### 3. Testes e Cobertura

Para executar os testes unitários, testes de integração e gerar o relatório de cobertura (JaCoCo):

```bash
cd backend
./mvnw test
# Relatório HTML disponível em: backend/target/site/jacoco/index.html

```

---

## Nota de Transparência sobre Desenvolvimento

Este projeto está sendo desenvolvido com o auxílio do **Google Gemini** como ferramenta de apoio e aceleração de produtividade — utilizado para gerar trechos de código repetitivo (*boilerplate*), acelerar a escrita inicial e ponderar alternativas técnicas durante o processo.

Toda a arquitetura, definição de escopo, regras de negócio e decisões finais são tomadas de forma humana, e **100% do código gerado ou sugerido passa por revisão, validação e ajustes manuais** antes de ser incorporado ao repositório.