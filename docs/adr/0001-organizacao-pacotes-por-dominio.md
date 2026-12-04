# ADR 0001: Organização de Pacotes do Backend por Domínio (Package by Feature)

* **Status:** Aceito
* **Data:** 2026-11-29

## Contexto
Para a estruturação inicial da API REST em Spring Boot, avaliaram-se duas abordagens clássicas de organização de pacotes Java:
1. **Por camada técnica (*Package by Layer*):** `controller/`, `service/`, `repository/`, `entity/`.
2. **Por domínio (*Package by Feature*):** `user/`, `organization/`, `appointment/`, acompanhados de um pacote `common/` para infraestrutura transversal (segurança, exceções globais).

## Decisão
Adotar a organização **por domínio (*Package by Feature*)**, agrupando entidade, repositório, regras de negócio, controladores e DTOs dentro do contexto funcional ao qual pertencem.

## Consequências
### Positivas
* **Alta coesão e facilidade de manutenção:** Alterações em uma regra de negócio (ex.: ciclo de vida do agendamento) ficam concentradas em um único pacote, evitando navegação excessiva entre camadas.
* **Encapsulamento:** Permite restringir a visibilidade de classes internas (`package-private`) quando não precisarem ser expostas a outros domínios.
* **Evolução modular:** Facilita uma eventual adoção de *Spring Modulith* ou extração de contextos no futuro.

### Negativas / Trade-offs
* **Infraestrutura compartilhada:** Recursos transversais (como filtros JWT e tratamento global de exceções) exigem um pacote dedicado (`common/`) para evitar duplicação ou dependências circulares entre domínios.
* **Fronteiras de domínio:** Exige atenção inicial para decidir onde posicionar conceitos na fronteira entre dois domínios (ex.: escalas de atendentes vinculadas a unidades da organização).