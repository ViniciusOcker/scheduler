# ADR 0002: Convenção de Nomenclatura de Código em Português

* **Status:** Aceito
* **Data:** 2026-11-30

## Contexto
Durante a definição da estrutura do código-fonte no backend Java/Spring, avaliou-se o uso de inglês versus português para pacotes, classes, atributos e tabelas do banco de dados. Como o Java não suporta caracteres acentuados em identificadores sem prejuízo de legibilidade e padrão, ponderou-se o risco de ambiguidade em termos sem acento contra a naturalidade de expressar regras de negócio do domínio brasileiro.

## Decisão
Adotar o **padrão híbrido convencional do ecossistema Java brasileiro**:
* **Conceitos do domínio, pacotes, entidades, métodos e colunas de banco:** escritos em **português sem acentos** (ex.: `usuario`, `organizacao`, `agendamento`, `criadoEm`).
* **Sufixos arquiteturais e técnicos do framework:** mantidos em **inglês** (ex.: `Controller`, `Service`, `Repository`, `Request`, `Response`, `Config`, `Filter`).

Para mitigar ambiguidades decorrentes da ausência de acentuação, os identificadores devem priorizar termos compostos e descritivos (ex.: `statusAgendamento`, `expiraEmSegundos`) em vez de abreviações genéricas.

## Consequências
### Positivas
* **Fidelidade semântica ao domínio:** Evita traduções artificiais de conceitos específicos da operação (ex.: *oscilação*, *secretária*, *unidade*) e mantém o código alinhado aos requisitos levantados.
* **Menor colisão com palavras reservadas:** Reduz significativamente o risco de conflito com palavras-chave do SQL e do Java (como `user`, `order`, `group`).

### Negativas / Trade-offs
* **Ausência de acentuação:** Exige atenção na escolha de nomes claros para evitar dupla interpretação em palavras homógrafas sem acento.
* **Barreira idiomática:** Limita a leitura direta do domínio a desenvolvedores lusófonos (aceitável dado o escopo de portfólio individual).