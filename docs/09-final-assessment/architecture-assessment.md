# Avaliação e defesa da arquitetura

## Final assessment

**Demonstração local validada.** Na revisão `7c9866ea24f7`, com Spring Boot 3.5.16 e Angular 21.2.27 após M10.1, os cenários locais de FR-001, FR-002, FR-003, FR-004, FR-008 e NFR-001 a NFR-004 passaram. A [matriz de rastreabilidade](../02-requirements/traceability-matrix.md) vincula esses requisitos às decisões, componentes e testes.

No M12, o [Quick Start](../../README.md#quick-start) passou após clone local limpo em Compose isolado. A execução gerou credenciais e chaves, provisionou os dados antes do scheduler, compilou os backends e o frontend e passou nos smoke tests. OpenAPI e Swagger UI responderam em loopback. O Nginx devolveu HTTP 404 para rotas M2M, de monitoramento e OpenAPI. Maven passou em 15 testes unitários e 19 de integração com PostgreSQL, Angular em cinco testes e o gate em dez testes unitários.

### Funcionalidades e diferenciais

- **Obrigatórios.** Lançamentos com sinal e precisão decimal, fechamento e recuperação cronológicos, relatórios D-1 e por período, login e isolamento entre os serviços. A prevenção de duplicatas e o bloqueio em caso de divergência foram exercitados nos testes de concorrência e persistência. [Validação](../06-validation/validation-strategy.md).
- **Diferenciais entregues.** Frontend na mesma origem com RBAC para os fluxos implementados, provisionamento de demonstração repetível, pipeline com artefatos de teste e gates, observabilidade por perfil e gestão de APIs documentada. Auditoria, saldo preliminar e CRUD de usuários permaneceram fora da entrega. [Frontend](../05-implementation/frontend-integration.md), [DevSecOps](../07-operations-and-security/devsecops-and-observability.md).
- **Proposta M13.** O deployment produtivo prevê duas réplicas por componente, dois bancos HA separados, coordenação do scheduler e proteção de borda. Esses mecanismos e RPO/RTO são propostas. Arquitetura de transição é **não aplicável** ao escopo sem legado identificado. [C4 e fluxos implementados](../03-target-architecture/diagrams/current-system.md), [deployment](../03-target-architecture/deployment-architecture.md), [segurança](../07-operations-and-security/production-security.md), [custos](../04-delivery-planning/cost-estimation.md).

## Challenge Compliance

### Mandatory Requirements

| Requisito | Status | Evidência |
|---|---|---|
| Mapeamento de domínios funcionais e capacidades de negócio | Atendido | [Arquitetura de negócio](../03-target-architecture/business-architecture.md) |
| Refinamento de requisitos funcionais e não funcionais | Atendido | [Requisitos](../02-requirements/requirements.md) e [rastreabilidade](../02-requirements/traceability-matrix.md) |
| Desenho completo da arquitetura alvo | Atendido no escopo do desafio | [Visões de arquitetura](../README.md) e [deployment produtivo proposto](../03-target-architecture/deployment-architecture.md) |
| Justificativa das decisões arquiteturais e tecnológicas | Atendido | [ADRs](../08-architecture-governance/decisions/README.md) e [tecnologias](../03-target-architecture/technology-architecture.md) |
| Implementação em linguagem de domínio do candidato | Atendido | [Backend Java 21](../../backend/pom.xml) |
| Testes | Validado na demonstração e no CI posterior | [Validação M12](#final-assessment) e [GitHub Actions de `f967d3f`](https://github.com/pedropacm/cash-flow-architecture-challenge/actions/runs/49961551291) |
| README com instruções claras de execução | Atendido | [Quick Start](../../README.md#quick-start) |
| Repositório público no GitHub | Atendido | [GitHub](https://github.com/pedropacm/cash-flow-architecture-challenge) |
| Documentação integral no repositório | Atendido | [Índice da documentação](../README.md) |

### Differentiators

| Requisito | Status | Evidência |
|---|---|---|
| Arquitetura de transição | Não aplicável. Escopo sem legado identificado | [Roadmap](../04-delivery-planning/implementation-roadmap.md#evolução-proposta) |
| Estimativa de custos de infraestrutura e licenças | Documentada para a demonstração e a referência produtiva | [Estimativa AWS e Google Cloud](../04-delivery-planning/cost-estimation.md) |
| Monitoramento e observabilidade | Perfil validado localmente. Alertas propostos | [Operação local](../07-operations-and-security/devsecops-and-observability.md#local-review-evidence) e [critérios de alerta](../07-operations-and-security/devsecops-and-observability.md#critérios-proativos-de-alerta) |
| Critérios de segurança para consumo e integração de serviços | JWT, RBAC e M2M validados localmente. Controles produtivos propostos | [Políticas de API](../03-target-architecture/integration-and-api-strategy.md#api-policies) e [segurança produtiva](../07-operations-and-security/production-security.md) |

### Non-functional Requirements

| Requisito | Status | Evidência |
|---|---|---|
| NFR-001 — Disponibilidade de Lançamentos com Consolidado indisponível | Validado na demonstração | [Respostas durante a interrupção](../06-validation/evidence/m12/outage.json) e [recuperação](../06-validation/evidence/m12/recovery.json) |
| NFR-002 — Suporte a 50 requisições/s no Consolidado | Validado na demonstração | [Sumário k6 M12](../06-validation/evidence/m12/k6-report.json) |
| NFR-003 — Perda máxima de 5% das requisições | Validado na demonstração, com zero perdas | [Sumário k6 M12](../06-validation/evidence/m12/k6-report.json) |

## Decisions and trade-offs

| Decisões | Benefício e consequência |
|---|---|
| ADR-001, ADR-003, ADR-005 | Lançamentos opera sem Consolidado. Cada serviço possui banco e papéis próprios. Fechar e ler movimentos depende de Lançamentos. A demonstração compartilha uma instância PostgreSQL e seu domínio de falha. |
| ADR-006, ADR-008, ADR-009 | Relatórios leem saldos pré-computados. A recuperação sequencial preserva o saldo acumulado e pode aumentar o tempo para regularizar várias datas pendentes. Um único scheduler foi exercitado. |
| ADR-007, ADR-013 | Imutabilidade e locks por data incluem escritas admitidas. Contenção pode atrasar fechamento ou retornar erro recuperável. Chave idêntica permite reaproveitar o resultado. Divergência exige investigação. |
| ADR-012, ADR-014 | Verificação local de RS256 e escopos M2M reduzem dependências. Tokens de usuário emitidos permanecem utilizáveis até o vencimento. |

[Registro de decisões](../08-architecture-governance/decisions/README.md).

## Post-remediation outage and load

Em 16/12/2026, com apenas o Consolidado parado, D-1 retornou 502 no Nginx. Login novo retornou 200, e Lançamentos aceitou crédito de 19,87501 e débito de −7,12509 com HTTP 201. GET retornou os valores exatos durante e depois da falha. Após a retomada, D-1 de 15/12/2026 retornou 200 e saldo de R$ 100,25. [Estado dos serviços](../06-validation/evidence/m12/outage-services.json), [respostas](../06-validation/evidence/m12/outage.json), [recuperação](../06-validation/evidence/m12/recovery.json).

k6 2.4.0 enviou 50 req/s por 60 s via Nginx, com timeout de 2 s e JWT obtido antes da carga. Houve **3.000 sucessos em 3.000** (mínimo de 2.850), **zero perdas** e **50 req/s efetivos**. O sucesso exigia HTTP 200 e o relatório persistido esperado. [Sumário k6](../06-validation/evidence/m12/k6-report.json).

| Latência (ms) | p50 | p95 | p99 | Máxima |
|---|---:|---:|---:|---:|
| Tempo total no cliente | 5,00 | 7,00 | 10,00 | 25,00 |
| Duração HTTP do k6 | 4,41 | 6,79 | 8,89 | 20,49 |

O timer Spring registrou 3.000 observações adicionais e 8,3087 s acumulados, média de **2,77 ms**. A máxima móvel de **94,07 ms** incluiu o preflight e ficou estável. É um limite superior no intervalo observado, abaixo do orçamento interno de 1.500 ms. O timer de cliente inclui as camadas de rede e proxy. A medição não valida um deadline rígido. [Timer antes](../06-validation/evidence/m12/server-before.json), [timer depois](../06-validation/evidence/m12/server-after.json).

O gerador e os serviços compartilharam uma rede Compose isolada em WSL2, Docker Desktop 29.10.1, Compose 5.8.1, 10 CPUs lógicas, 7,76 GiB e PostgreSQL 17.7. A carga consultou um saldo D-1 aquecido, sem escrita concorrente gerada pelo ensaio. A primeira tentativa foi inválida por registrar 3.001 disparos no limite dos 60 s. O script passou a excluir callbacks fora da janela. O ensaio válido manteve os critérios e a contabilização completa. [Ambiente](../06-validation/evidence/m12/environment.txt), [imagens](../06-validation/evidence/m12/images.txt), [primeira tentativa](../06-validation/evidence/m12/first-attempt-k6-report.json), [evidência original M9](../06-validation/evidence/m9/), [reprodução](../06-validation/quality-and-performance.md#reproduce).

## Limitations and production evolution

- O [ADR-015](../08-architecture-governance/decisions/015-temporary-local-demo-vulnerability-acceptance.md) aceita temporariamente 23 achados HIGH/CRITICAL distintos somente para a demonstração. São dois CRITICAL de Spring MVC presentes em ambos os inventários de execução e 21 HIGH do `tar` 7.5.24 de desenvolvimento, agrupados em uma entrada HIGH no npm audit. No M12, Trivy e gate estrito retornaram os mesmos 23 bloqueios no escopo estrito. Validade até **15/01/2027 às 22h05 BRT**. Produção permanece proibida. [Remediação](../07-operations-and-security/vulnerability-remediation.md).
- Gitleaks não apontou segredos no M12 (árvore local e 25 commits examinados). O inventário de dependências cobre runtime Java e lockfile npm, sem varrer o sistema operacional das imagens. CI hospedado e navegação manual ficaram fora da avaliação M12.
- Permanecem pendentes testes com escrita sustentada durante o fechamento, restauração, perda de zona, eleição de scheduler e recuperação regional. Os custos dependem de demanda e retenção reais, de cotações atualizadas e de premissas de segurança, operação e disponibilidade ainda a aprovar.

## Revisão documental M13

A revisão conferiu navegação, diagramas Mermaid, requisitos, decisões e aderência dos fluxos ao código. As 17 evidências versionadas do M9 e M12 foram preservadas byte a byte. O gate passou em seus dez testes unitários e teve sua política comparada com a versão anterior. O Gitleaks não apontou vazamentos na árvore revisada ou nos 27 commits examinados. A revisão reutilizou os resultados funcionais e de carga do M12.

## Five-minute demonstration

Inicie antes da apresentação um ambiente novo pelo [Quick Start](../../README.md#quick-start). Consulte as senhas em `.env.demo` de forma privada.

| Tempo | Ação |
|---|---|
| 0:00–1:00 | Abra o [frontend](http://127.0.0.1:18080) e entre como `funcionario`. Mostre as ações em **Lançamentos**. |
| 1:00–2:00 | Registre **Crédito** de `19,87` e **Débito** de `7,12` para hoje. Mostre o sinal e a confirmação. |
| 2:00–3:00 | Saia, entre como `gestor` e acione **Consultar D-1**. Mostre créditos de R$ 125,50, débitos de −R$ 25,25 e saldo de R$ 100,25. |
| 3:00–4:00 | Consulte um período que inclua a data inicial histórica e hoje. Mostre a indicação de dias sem consolidação e o saldo persistido. Se o ambiente já existia, inclua a data inicial original. |
| 4:00–5:00 | Use os [diagramas](../03-target-architecture/diagrams/current-system.md) e a [medição M12](#post-remediation-outage-and-load) para explicar o isolamento, a recuperação e os limites do aceite local. |
