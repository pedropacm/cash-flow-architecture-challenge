# Arquitetura de negócio

O fluxo inicia com o registro da movimentação. Funcionários registram lançamentos, contadores registram e consultam relatórios, gestores consultam relatórios. Encerrado o dia no fuso financeiro, o sistema apura o saldo a partir do saldo anterior e das movimentações fechadas. Relatórios exibem os saldos já apurados e indicam dias faltantes no período.

| Capacidade | Realização no projeto |
|---|---|
| BC-001 | Lançamentos registra créditos e débitos imutáveis. FR-001, FR-002. |
| BC-002 | Consolidado calcula e persiste saldos diários na ordem financeira. FR-003. |
| BC-003 | Consolidado fornece D-1 e consulta por período. FR-004. |
| BC-004 | Módulo de usuários autentica e fornece a identidade e o perfil usados na autorização. FR-008. |

As definições de BC, FR, NFR e BR e a separação de escopo estão nos [requisitos](../02-requirements/requirements.md) e na [rastreabilidade](../02-requirements/traceability-matrix.md). [Stakeholders](../01-architecture-vision/stakeholders.md).
