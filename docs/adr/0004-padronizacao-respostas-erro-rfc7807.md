# ADR 0004: Padronização de Respostas de Erro HTTP com RFC 7807 (ProblemDetail)

* **Status:** Aceito
* **Data:** 2026-12-04

## Contexto
Em APIs REST que atendem clientes web (React), respostas de erro inconsistentes entre diferentes endpoints (como estruturas ad-hoc `{ "erro": "..." }` ou `{ "mensagem": "..." }`) dificultam o tratamento centralizado no frontend e aumentam o risco de exposição acidental de *stack traces* ou detalhes internos da infraestrutura em falhas não tratadas.

Avaliou-se criar um DTO de erro proprietário versus utilizar o padrão aberto **RFC 7807** (atualizado pela **RFC 9457** — *Problem Details for HTTP APIs*), suportado nativamente pelo Spring Framework através da classe `org.springframework.http.ProblemDetail`.

## Decisão
Adotar o formato **RFC 7807 (`application/problem+json`)** via `ProblemDetail` como contrato único de erro da API REST, centralizado em um `@RestControllerAdvice` (`GlobalExceptionHandler`):

1. **Exceções de Domínio Tipadas:** Regras de negócio violadas na camada `Service` lançam subclasses semânticas de `NegocioException` (ex.: `EmailJaCadastradoException`, `CredenciaisInvalidasException`, `UsuarioInativoOuBloqueadoException`), desacoplando o domínio de códigos HTTP específicos.
2. **Mapeamento Centralizado:** O `GlobalExceptionHandler` traduz cada exceção para o status HTTP correspondente (`400`, `401`, `403`, `409`, `422`, `500`), preenchendo:
   * `type`: URN categorizando o erro (ex.: `urn:scheduler:erro:validacao`).
   * `title`: Resumo curto e estável do problema.
   * `status`: Código de status HTTP numérico.
   * `detail`: Descrição específica da ocorrência (sem detalhes sensíveis em erros `500`).
   * `instance`: Caminho da requisição (preenchido automaticamente pelo Spring).
   * Propriedades estendidas: `timestamp` em todas as respostas e mapa `erros` (campo → mensagem) para falhas de Bean Validation (`MethodArgumentNotValidException`).

## Consequências
### Positivas
* **Contrato previsível e padronizado:** Segue uma especificação IETF amplamente adotada, eliminando necessidade de DTOs customizados de erro.
* **Desacoplamento da camada de negócio:** Serviços lançam exceções de domínio expressivas sem depender de `ResponseStatusException`.
* **Segurança por padrão:** Falhas inesperadas (`Exception`) são registradas apenas nos logs internos e retornam uma resposta `500` genérica ao cliente.

### Negativas / Trade-offs
* **Mapeamento explícito por exceção:** Cada nova exceção de domínio que exija um status HTTP distinto de `422 Unprocessable Entity` precisa ser registrada explicitamente no `GlobalExceptionHandler`.