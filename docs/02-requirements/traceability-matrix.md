# Matriz de rastreabilidade

| Requisito | Implementação | Evidência |
|---|---|---|
| FR-001, FR-002 · BR-001, BR-002, BR-004 | [Lançamentos](../05-implementation/financial-entries.md#api-behavior), precisão decimal, idempotência, locks por dia e registros imutáveis | [Testes de lançamentos](../../backend/entries/src/test/java/com/cashflow/entries/entry/FinancialEntriesIT.java) e [smoke via proxy](../../frontend/tests/integration-smoke.mjs) |
| FR-003 · BR-003, BR-005, BR-009 a BR-012 | [Consolidação](../05-implementation/consolidation.md), calendário comum, fechamento, recuperação, cálculo e bloqueio por divergência | [Testes de consolidação](../../backend/consolidation/src/test/java/com/cashflow/consolidation/balance/ConsolidationIT.java) e [teste de totais](../../backend/consolidation/src/test/java/com/cashflow/consolidation/balance/DailyTotalsTest.java) |
| FR-004 | [Relatórios D-1 e por período](../05-implementation/consolidation.md#reports), consultados no banco do Consolidado | [Testes de API, acesso e independência](../../backend/consolidation/src/test/java/com/cashflow/consolidation/balance/ConsolidationIT.java) e [smoke via proxy](../../frontend/tests/integration-smoke.mjs) |
| FR-008 | [Login com JWT e autorização por perfil](../05-implementation/financial-entries.md#api-behavior), validação local e identidade M2M | [Testes de credenciais, assinatura e permissões](../../backend/entries/src/test/java/com/cashflow/entries/entry/FinancialEntriesIT.java) e [testes do frontend](../../frontend/tests/cash-flow.test.mjs) |
| NFR-001 | [Serviços independentes](../08-architecture-governance/decisions/README.md), com dependência de fechamento do Consolidado para Lançamentos | [Cenário M9](../06-validation/quality-and-performance.md#nfr-001--passed) verifica login e persistência de crédito e débito com apenas o Consolidado parado, além da recuperação de D-1 após o retorno |
| NFR-002, NFR-003 · BR-007 | Consulta local de saldos persistidos | [Medição M9 com k6 2.4.0](../06-validation/quality-and-performance.md#nfr-002-and-nfr-003--load-results), 50 req/s por 60 s pelo Nginx |
| NFR-004 · BR-004, BR-005 | Permissões de banco para lançamentos somente de leitura e inserção, saldos imutáveis, validação idempotente e bloqueio por divergência | [Evidências M9 de integridade, concorrência e contenção](../06-validation/quality-and-performance.md#nfr-004--passed-in-the-existing-postgresql-tests) |

Os [ADRs](../08-architecture-governance/decisions/README.md) associam cada decisão aos requisitos e princípios que a motivaram. Consulte o [README](../../README.md#quick-start) para reprodução da demonstração e execução dos testes.

A [avaliação final M12](../09-final-assessment/architecture-assessment.md) registra a validação na versão posterior à remediação do M10.1. As [medições M12 de resiliência e carga](../09-final-assessment/architecture-assessment.md#post-remediation-outage-and-load) estão separadas das evidências históricas do M9.

## Vínculos com a arquitetura

Os [princípios AP](../00-foundation/architecture-principles/README.md) orientam os [ADRs](../08-architecture-governance/decisions/README.md). Os [ABB e SBB](../08-architecture-governance/architecture-repository.md#architecture-building-blocks) ligam a capacidade arquitetural aos componentes que a realizam. A tabela complementa as evidências acima e mantém a definição de cada identificador em seu artefato de origem.

| Requisito / capacidade | Decisões e princípios | Blocos |
|---|---|---|
| BC-001 · FR-001, FR-002 · BR-001, BR-002, BR-004, BR-009 | ADR-001, ADR-004, ADR-007, ADR-013 · AP-001, AP-002, AP-005 | ABB-001 → SBB-001/SBB-005, ABB-004 → SBB-004 |
| BC-002 · FR-003 · BR-003, BR-005, BR-009 a BR-012 | ADR-004, ADR-005, ADR-006, ADR-008, ADR-009, ADR-013, ADR-014 · AP-002, AP-003, AP-005 | ABB-002 → SBB-002/SBB-003/SBB-005 |
| BC-003 · FR-004 | ADR-006, ADR-012 · AP-001, AP-002 | ABB-002 → SBB-002/SBB-005, ABB-004 → SBB-004 |
| BC-004 · FR-008 · BR-008 | ADR-002, ADR-012, ADR-014 · AP-001, AP-003, AP-005 | ABB-003 → SBB-003/SBB-001, ABB-004 → SBB-004 |
| NFR-001 | ADR-001, ADR-003, ADR-005 · AP-001, AP-003 | ABB-001 → SBB-001, ABB-002 → SBB-002, ABB-007 → SBB-007 |
| NFR-002, NFR-003 · BR-007 | ADR-001, ADR-006, ADR-012 · AP-001, AP-002 | ABB-002 → SBB-002/SBB-005, ABB-006 → SBB-006, ABB-007 → SBB-007 |
| NFR-004 · BR-004, BR-005, BR-009 | ADR-003, ADR-004, ADR-007, ADR-009, ADR-013 · AP-001, AP-005 | ABB-005 → SBB-001/SBB-002/SBB-005, ABB-007 → SBB-007 |

FR-005, FR-006 e FR-007 (incluindo o CRUD de BR-006) são opcionais e não foram implementados. FR-009 está parcialmente coberto pelo RBAC e pela interface nos fluxos entregues, sem a auditoria opcional. O ADR-015 e a validação de segurança estão vinculados ao ABB-007/SBB-007 por meio do [gate documentado](../07-operations-and-security/devsecops-and-observability.md#m102--temporary-local-demo-acceptance).

O AP-004 orienta a adequação às restrições e aos padrões organizacionais. Java/Spring, Angular e Compose são tecnologias adotadas neste projeto. Identidade corporativa, nuvem e plataforma de APIs permanecem sujeitas às decisões do ambiente de destino. [Princípio](../00-foundation/architecture-principles/AP-004-organizational-alignment.md), [premissas](assumptions-and-constraints.md).
