# Abordagem de arquitetura

O TOGAF ADM orientou a sequência de investigação e decisão. O arc42 orientou o conteúdo produzido. O projeto adotou os elementos úteis para uma solução nova, de escopo controlado e execução local. As entregas e as revisões estão identificadas no [histórico](../04-delivery-planning/implementation-roadmap.md). [Referência TOGAF](https://www.opengroup.org/togaf), [referência arc42](https://arc42.org/).

| Histórico | Elementos do ADM aplicados |
|---|---|
| M0 | Preliminary Phase. Definição dos princípios e organização do trabalho. |
| M1 | Phase A. Visão, contexto e partes interessadas. |
| M2–M3 | Requirements Management. Identificação e refinamento de capacidades e critérios. O trabalho continuou transversal ao longo da arquitetura, implementação e validação. |
| M4–M7 | Phases B, C e D. Visões de negócio, dados, aplicações e tecnologia desenvolvidas em conjunto. |
| Planejamento da implementação | Elementos de E e F. Sequência incremental e priorização por dependência e risco. O histórico sustenta o roadmap, sem programa de migração ou portfólio corporativo. |
| M8 | Implementação e elementos de G. Revisão do alinhamento da implementação com a arquitetura. |
| M9–M10 | Validação e governança da implementação, incluindo testes, gates e tratamento de riscos. |
| M11 | Repositório arquitetural e governança transversal. |
| M12–M13 | Avaliação, defesa e preparação para evolução. Phase H aparece como estratégia futura de revisão dos artefatos e decisões diante de mudanças. |

Arquitetura de transição e plano de migração são não aplicáveis ao escopo sem legado identificado. Contratos, decisões e testes foram mantidos conforme sua responsabilidade. O repositório concentra a governança do projeto e propõe referências cuja adoção corporativa dependeria de avaliação própria.

| Seção arc42 | Artefato ou aplicação |
|---|---|
| 1. Introduction and Goals | [Visão e objetivos](../01-architecture-vision/architecture-vision.md) e [stakeholders](../01-architecture-vision/stakeholders.md) |
| 2. Architecture Constraints | [Premissas e restrições](../02-requirements/assumptions-and-constraints.md) |
| 3. System Scope and Context | [Contexto](../01-architecture-vision/context-and-scope.md) e [C4](../03-target-architecture/diagrams/current-system.md) |
| 4. Solution Strategy | [Aplicações](../03-target-architecture/application-architecture.md) e [decisões](../08-architecture-governance/decisions/README.md) |
| 5. Building Block View | [Contêineres](../03-target-architecture/diagrams/current-system.md) e [ABB/SBB](../08-architecture-governance/architecture-repository.md#architecture-building-blocks) |
| 6. Runtime View | [Sequências](../03-target-architecture/diagrams/current-system.md#sequências) e [integração](../03-target-architecture/integration-and-api-strategy.md) |
| 7. Deployment View | [Deployment atual e proposto](../03-target-architecture/deployment-architecture.md) |
| 8. Cross-cutting Concepts | [Dados](../03-target-architecture/data-architecture.md), [integração](../03-target-architecture/integration-and-api-strategy.md) e [segurança](../07-operations-and-security/production-security.md) |
| 9. Architecture Decisions | [ADRs centralizados](../08-architecture-governance/decisions/README.md) |
| 10. Quality Requirements | [NFRs](../02-requirements/requirements.md#3-non-functional-requirements), [estratégia de validação](../06-validation/validation-strategy.md) e [rastreabilidade](../02-requirements/traceability-matrix.md) |
| 11. Risks and Technical Debt | [Avaliação](../09-final-assessment/architecture-assessment.md) e [remediação](../07-operations-and-security/vulnerability-remediation.md) |
| 12. Glossary | [Glossário](../glossary.md) |
