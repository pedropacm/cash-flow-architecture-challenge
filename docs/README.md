# Solution Architecture Document

A documentação da solução utiliza uma estrutura baseada no template arc42, complementada por artefatos de arquitetura de negócios, dados e governança.

## Architecture Documentation

- [Introdução e objetivos](01-introduction-and-goals.md)
- [Restrições](02-architecture-constraints.md)
- [Contexto e escopo](03-context-and-scope.md)
- [Estratégia, diagramas, implantação, decisões e validação](04-solution-strategy.md)

## Business Architecture

- [Architecture Vision](business/architecture-vision.md)
- [Stakeholders](business/stakeholders.md)

## Requirements

- [Requisitos, regras de negócio e prioridades](requirements/requirements.md)
- [Premissas](requirements/assumptions.md)

## Operação

- [Pipeline, segurança, observabilidade e políticas de API](devsecops-and-observability.md)
- [Resultados do gate de vulnerabilidades](devsecops-and-observability.md#vulnerability-gate-result)

## Architecture Repository

- [Architectural Assets](../architecture/README.md)

## Rastreabilidade da implementação

| Requisito | Implementação | Evidência |
|---|---|---|
| FR-001, FR-002 · BR-001, BR-002, BR-004 | [Lançamentos](financial-entries.md#api-behavior), precisão decimal, idempotência, locks por dia e registros imutáveis | [Testes de lançamentos](../backend/entries/src/test/java/com/cashflow/entries/entry/FinancialEntriesIT.java) e [smoke via proxy](../frontend/tests/integration-smoke.mjs) |
| FR-003 · BR-003, BR-005, BR-009 a BR-012 | [Consolidação](consolidation.md), calendário comum, fechamento, recuperação, cálculo e bloqueio por divergência | [Testes de consolidação](../backend/consolidation/src/test/java/com/cashflow/consolidation/balance/ConsolidationIT.java) e [teste de totais](../backend/consolidation/src/test/java/com/cashflow/consolidation/balance/DailyTotalsTest.java) |
| FR-004 | [Relatórios D-1 e por período](consolidation.md#reports), consultados no banco do Consolidado | [Testes de API, acesso e independência](../backend/consolidation/src/test/java/com/cashflow/consolidation/balance/ConsolidationIT.java) e [smoke via proxy](../frontend/tests/integration-smoke.mjs) |
| FR-008 | [Login com JWT e autorização por perfil](financial-entries.md#api-behavior), validação local e identidade M2M | [Testes de credenciais, assinatura e permissões](../backend/entries/src/test/java/com/cashflow/entries/entry/FinancialEntriesIT.java) e [testes do frontend](../frontend/tests/cash-flow.test.mjs) |
| NFR-001 | [Serviços independentes](04-solution-strategy.md#6-architecture-decisions), com dependência de fechamento do Consolidado para Lançamentos | [Cenário M9](quality-and-performance.md#nfr-001--passed) verifica login e persistência de crédito e débito com apenas o Consolidado parado, além da recuperação de D-1 após o retorno |
| NFR-002, NFR-003 · BR-007 | Consulta local de saldos persistidos | [Medição M9 com k6 2.4.0](quality-and-performance.md#nfr-002-and-nfr-003--load-results), 50 req/s por 60 s pelo Nginx |
| NFR-004 · BR-004, BR-005 | Permissões de banco para lançamentos somente de leitura e inserção, saldos imutáveis, validação idempotente e bloqueio por divergência | [Evidências M9 de integridade, concorrência e contenção](quality-and-performance.md#nfr-004--passed-in-the-existing-postgresql-tests) |

Os [ADRs](04-solution-strategy.md#6-architecture-decisions) associam cada decisão aos requisitos e princípios que a motivaram. Consulte o [README](../README.md#quick-start) para reprodução da demonstração e execução dos testes.

A [avaliação final M12](architecture-assessment.md) registra a validação na versão posterior à remediação do M10.1. As [medições M12 de resiliência e carga](architecture-assessment.md#post-remediation-outage-and-load) estão separadas das evidências históricas do M9.

## References

- [arc42](https://arc42.org/)
- [TOGAF](https://www.opengroup.org/togaf)
