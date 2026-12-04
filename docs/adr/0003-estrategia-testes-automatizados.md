# ADR 0003: Estratégia de Testes Automatizados Integrada ao Desenvolvimento

* **Status:** Aceito
* **Data:** 2026-11-30

## Contexto
Para garantir a confiabilidade das regras de negócio e prevenir regressões à medida que novos domínios forem adicionados, definiu-se que a escrita de testes não será postergada para o final do projeto, mas executada em paralelo a cada arco funcional desenvolvido.

## Decisão
Adotar uma pirâmide pragmática de testes para cada arco entregue antes de avançar para o próximo domínio:
1. **Testes Unitários (JUnit 5 + Mockito):** Focados nas classes de regra de negócio (`Service` e componentes utilitários como `JwtService`), isolando dependências externas para validar fluxos felizes, exceções de negócio e casos de borda rapidamente.
2. **Testes de Integração (Spring Boot Test + MockMvc + H2 em modo PostgreSQL):** Focados no fluxo completo HTTP (`Controller` → `SecurityFilterChain` → `Service` → `Repository` → Banco em memória com perfil `test`), validando contratos JSON, códigos de status HTTP, validações de entrada (`Bean Validation`) e filtros de segurança.

## Consequências
### Positivas
* **Feedback imediato e confiança:** Cada arco (ex.: autenticação, organizações, agendamentos) só é considerado concluído após passar na suíte de testes unitários e de integração.
* **Documentação viva:** Os testes de integração servem como especificação executável dos contratos da API REST.

### Negativas / Trade-offs
* **Custo inicial maior por entrega:** Aumenta o tempo de implementação de cada funcionalidade, exigindo disciplina para não pular etapas.
* **Diferenças pontuais de dialeto SQL:** O uso do H2 com `MODE=PostgreSQL` agiliza a execução sem depender de containers no CI/local, mas exige cautela caso sejam utilizadas queries nativas muito específicas do PostgreSQL no futuro.