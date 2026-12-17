# Roadmap de implementação

Os agrupamentos correspondem ao histórico do Git. M2–M3 e M4–M7 aparecem em lotes documentais, sem assumir entregas isoladas por fase.

| Milestone | Entrega observada | Marco no Git |
|---|---|---|
| M0 | Base documental e princípios | `9ce3f28`, `9388864`, PR #14 |
| M1 | Visão, contexto e objetivos | `c923326`, `5433034`, PR #15 |
| M2–M3 | Capacidades e refinamento de requisitos | `734b4a7`, `39cefac`, PR #16 |
| M4–M7 | Estratégia, decisões, arquitetura alvo e validação prevista | `355fd2b`, `875a697`, PR #17 |
| M8 | Bootstrap, Lançamentos e Usuários, Consolidado, frontend e revisão do Quick Start | `617fd37` a `8001145`, PR #18 |
| M9 | Resiliência, carga e integridade financeira | `d0c8fe6`, `3489ab7`, PR #19 |
| M10 | CI, observabilidade e segurança, remediação M10.1 e aceitação temporária M10.2 | `603be66`, `8aecd1d`, `e804e0d`, PR #20 |
| M11 | Repositório de arquitetura, ABB/SBB e governança | `cfbf2e8`, PR #21 |
| M12 | Avaliação, demonstração e revalidação pós-remediação | `474aba7`, `64756c6` |
| M13 | Reorganização documental, mapeamento TOGAF/arc42, complementação da arquitetura produtiva, estimativa AWS/Google Cloud e revisão final dos requisitos do desafio | `f967d3f` |

## Evolução proposta

Arquitetura de transição **não aplicável**. O escopo descreve uma solução nova, sem sistema legado identificado nem migração de dados exigida. Uma descoberta posterior de legado exige revisar esta premissa.

Para uma futura implantação, resolver o bloqueio de segurança e validar o gate estrito. Em seguida, confirmar demanda e custos, ensaiar carga representativa, falhas de zona, restauração e recuperação do scheduler. Revisar RPO/RTO com os responsáveis de negócio e operação antes de aprovar o deployment. [ADR-015](../08-architecture-governance/decisions/015-temporary-local-demo-vulnerability-acceptance.md), [deployment](../03-target-architecture/deployment-architecture.md), [custos](cost-estimation.md).
