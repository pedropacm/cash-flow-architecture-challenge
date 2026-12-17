# Architecture Repository

## Purpose

Centralizar, organizar, versionar e facilitar a evolução e reutilização dos artefatos arquiteturais produzidos durante o desenvolvimento da solução.

## Architecture Principles

[Princípios arquiteturais](../00-foundation/architecture-principles/README.md)

## Architecture Decision Records

As decisões vigentes (ADR-001 a ADR-014) estão no [registro de decisões da estratégia da solução](decisions/README.md). O [ADR-015](decisions/015-temporary-local-demo-vulnerability-acceptance.md) registra a aceitação temporária para a demonstração local. O diretório também contém o modelo para decisões futuras.

- [ADR Template](decisions/000-template.md)

## Architecture Standards

| Área | Padrão aplicado | Referência |
|---|---|---|
| Serviços e integração | Lançamentos e consolidação com deploy independente. O consolidado usa HTTP/REST para fechamento e leitura de lançamentos. A escrita de lançamentos funciona com o consolidado indisponível. | [ADR-001 e ADR-005](decisions/README.md) e [evidência de isolamento](../06-validation/quality-and-performance.md#nfr-001--passed) |
| Contratos de API | Rotas públicas versionadas em `/api/v1`, JSON UTF-8, OpenAPI 3 e respostas de erro conforme RFC 9457. A lista de rotas do Nginx mantém APIs internas fora da interface pública. | [API Policies](../03-target-architecture/integration-and-api-strategy.md#api-policies) e [configuração do proxy](../../frontend/nginx.conf.template) |
| Dados e integridade | Bancos lógicos PostgreSQL por serviço na demonstração, com migrations Flyway versionadas. Valores decimais exatos, calendário financeiro comum, registros financeiros imutáveis, idempotência e locks transacionais por dia. | [Estratégia de dados](../03-target-architecture/data-architecture.md) e [evidências de integridade](../06-validation/quality-and-performance.md#nfr-004--passed-in-the-existing-postgresql-tests) |
| Identidade e operação | JWT RS256 validado localmente, RBAC e identidade M2M com escopos próprios. Segredos fora do Git, correlação de requisições por ID, health checks e perfil local opcional de métricas. | [Segurança, observabilidade e políticas de acesso](../07-operations-and-security/devsecops-and-observability.md) |
| Entrega e contribuição | Java 21 e Spring Boot com Maven Wrapper, Angular com npm e execução local pelo Docker Compose. Builds, testes e verificações de segurança no GitHub Actions. Nomenclatura e fluxo de contribuição seguem as instruções do repositório. | [Technology Architecture](../03-target-architecture/technology-architecture.md), [workflow](../../.github/workflows/bootstrap.yml), [AGENTS.md](../../AGENTS.md) e [CONTRIBUTING.md](../../CONTRIBUTING.md) |

## Architecture Building Blocks

Os ABBs descrevem capacidades que podem ser reavaliadas em outra solução. A coluna de realização aponta para os componentes concretos do projeto.

| ABB | Capacidade reutilizável | Realização neste projeto |
|---|---|---|
| ABB-001 — Financial Entry Management | Registrar movimentações de forma íntegra e idempotente e fechar períodos com controle de concorrência. | SBB-001, SBB-005 |
| ABB-002 — Balance Consolidation and Reporting | Consolidar períodos em ordem, recuperar pendências e consultar saldos persistidos. | SBB-002, SBB-003, SBB-005 |
| ABB-003 — Identity and Access Control | Autenticar usuários e serviços, restringir acesso por perfil ou escopo e validar credenciais localmente. | SBB-001, SBB-002, SBB-003, SBB-004 |
| ABB-004 — User Interaction | Disponibilizar lançamento e consulta de relatórios de acordo com o perfil e preservar a precisão decimal nas operações de interface. | SBB-001, SBB-002, SBB-004 |
| ABB-005 — Data Ownership and Persistence | Isolar a propriedade dos dados, versionar o esquema de cada serviço e restringir alterações em registros históricos. | SBB-001, SBB-002, SBB-005 |
| ABB-006 — Operational Visibility | Verificar disponibilidade, correlacionar requisições e acompanhar latência, volume e erros. | SBB-001, SBB-002, SBB-006 |
| ABB-007 — Delivery and Quality Verification | Reproduzir builds e instalações locais e verificar comportamento, integração e riscos de dependências. | SBB-006, SBB-007 |

## Solution Building Blocks

| SBB | Componente implementado | Limite e artefato de referência |
|---|---|---|
| SBB-001 — Entries Service | Serviço Spring Boot de lançamentos e fechamento transacional do dia (AU-001). | Tem seu próprio banco lógico e pode receber lançamentos com o consolidado indisponível. [Entries](../05-implementation/financial-entries.md) |
| SBB-002 — Consolidation Service | Serviço Spring Boot com agendador, recuperação de pendências, cálculo e APIs de relatórios (AU-002). | Usa M2M para fechar e consultar o dia em Lançamentos. Os relatórios usam o banco do próprio Consolidado. [Consolidation](../05-implementation/consolidation.md) |
| SBB-003 — Identity Module | Módulo de usuários integrado a Lançamentos (AU-003), com autenticação e emissão de JWT para usuários e serviços. | Compartilha o deploy de Lançamentos. Os serviços validam os tokens localmente. [Políticas de acesso](../07-operations-and-security/devsecops-and-observability.md#api-access-and-corporate-gateway-evolution) |
| SBB-004 — Web Application and Reverse Proxy | Interface Angular (AU-004) servida pelo Nginx, que também encaminha as APIs públicas. | O proxy opera na mesma origem e encaminha somente as rotas públicas previstas. [Frontend](../05-implementation/frontend-integration.md) e [Nginx](../../frontend/nginx.conf.template) |
| SBB-005 — PostgreSQL and Flyway | Instância local compartilhada, com bancos lógicos, credenciais e migrations por serviço. | A instância é compartilhada na demonstração. Cada serviço é proprietário de seus dados. [Compose](../../compose.yaml) e migrations de [Lançamentos](../../backend/entries/src/main/resources/db/migration) e [Consolidado](../../backend/consolidation/src/main/resources/db/migration) |
| SBB-006 — Observability Profile | Actuator, Micrometer e logs correlacionados nos backends, com Prometheus e Grafana no perfil opcional. | A coleta usa um acesso dedicado. As rotas de monitoramento ficam fora do proxy público. [Operação local](../07-operations-and-security/devsecops-and-observability.md#local-monitoring) e [dashboard](../../infrastructure/observability/dashboards/cash-flow.json) |
| SBB-007 — Build and Verification Toolchain | Maven Wrapper, npm, scripts Compose, GitHub Actions, scanners de segurança e cenários de smoke e carga. | O workflow publica evidências de validação. O ensaio de carga é reproduzível por script e tem evidência própria. [Workflow](../../.github/workflows/bootstrap.yml) e [relatório de qualidade](../06-validation/quality-and-performance.md) |

## Reference Architectures

- **Referência aplicada no projeto.** A [estratégia da solução](../03-target-architecture/application-architecture.md) e as [visões C4](../03-target-architecture/diagrams/current-system.md#architecture-diagrams) descrevem a arquitetura implementada para a demonstração. O [Quick Start](../../README.md#quick-start) mostra como reproduzi-la.
- **Referências corporativas propostas.** A organização do repositório foi inspirada no TOGAF e a documentação da solução usa uma estrutura baseada em arc42. Os [princípios](../00-foundation/architecture-principles/README.md), o modelo de [ADR](decisions/000-template.md) e os ABBs podem apoiar avaliações em outros projetos. A adoção corporativa ou a evolução da gestão de APIs para [Apigee](../07-operations-and-security/devsecops-and-observability.md#api-access-and-corporate-gateway-evolution) depende de avaliação e decisão próprias. Apigee permanece como proposta, e o ambiente atual usa o proxy Nginx.

## Architecture Governance

1. **Propor e revisar.** A mudança segue o [fluxo de contribuição](../../CONTRIBUTING.md) e tramita em pull request. O [template de PR](../../.github/pull_request_template.md) reúne requisitos, impacto arquitetural, riscos e evidências. Mudanças arquiteturais relevantes usam um ADR para comparar alternativas, justificar a escolha e registrar consequências e validação.
2. **Aprovar e verificar.** A revisão confronta a proposta com os princípios, os contratos e as decisões vigentes. A aprovação arquitetural é registrada na revisão e no ADR aplicável. O [workflow](../../.github/workflows/bootstrap.yml) executa builds, testes, smoke tests e verificações de segurança, com relatórios como evidência. Os quality gates informam a aprovação, que também considera riscos e limites de escopo.
3. **Versionar e manter rastreabilidade.** A implementação, os ADRs e os artefatos afetados evoluem no mesmo fluxo Git. A [matriz de rastreabilidade](../02-requirements/traceability-matrix.md) liga requisitos aos componentes e testes. Um exemplo é o FR-003, que liga o agendamento e a recuperação do ADR-008 ao Consolidado e aos seus testes de integração.
4. **Reutilizar e evoluir.** Consulte o ABB, o contrato, o ADR e as evidências do SBB antes de reaproveitá-lo. Avalie o acoplamento ao domínio, os requisitos e o ambiente de destino. Se o contexto justificar outra decisão, registre a mudança em ADR e atualize os vínculos, os testes e a documentação afetada.

O [ADR-015](decisions/015-temporary-local-demo-vulnerability-acceptance.md) demonstra a aceitação explícita de um risco. A decisão identifica responsável, escopo, prazo, controles compensatórios e estratégia de remediação. O [arquivo de política](../../infrastructure/security/adr-015.json) vincula a decisão às exceções exatas que o gate pode reconhecer. O [modo estrito](../07-operations-and-security/devsecops-and-observability.md#m102--temporary-local-demo-acceptance) continua bloqueante e a aceitação da demonstração local não autoriza deploy em produção.

## Artifact Lifecycle

| Estado | Aplicação no projeto |
|---|---|
| Draft | O artefato é elaborado no Git com contexto e vínculos iniciais aos requisitos, princípios ou decisões. |
| Proposed | A proposta é submetida em PR para avaliação. Os impactos, as alternativas e a estratégia de validação ficam visíveis aos revisores. |
| Reviewed | A revisão registra observações, e o autor atualiza o artefato e as evidências conforme necessário. |
| Accepted | A decisão ou artefato aprovado passa a integrar a referência vigente, com histórico no Git e vínculos atualizados. Restrições de escopo e prazo continuam aplicáveis. |
| Deprecated / Superseded | O artefato descontinuado ou substituído permanece no histórico para consulta. A versão vigente aponta para o sucessor, quando houver, e os vínculos ativos são atualizados. |

## References

- TOGAF Architecture Repository
- Architecture Decision Records
- Architecture as Code
