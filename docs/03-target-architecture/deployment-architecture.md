# Arquitetura de deployment

## Implementação demonstrativa

O Docker Compose inicia Nginx/Angular, Lançamentos com módulo de usuários, Consolidado com um executor de scheduler e uma instância PostgreSQL com dois bancos e credenciais separados. Container, host, rede local, proxy e instância do PostgreSQL são pontos únicos de falha. Lançamentos tolera a parada do Consolidado, e o retorno recupera pendências. A perda do host ou da persistência compartilhada afeta os dois domínios. O volume local sobrevive a uma parada normal. [C4 da implementação](diagrams/current-system.md), [validação M12](../09-final-assessment/architecture-assessment.md#post-remediation-outage-and-load).

## Referência produtiva proposta

```mermaid
flowchart TB
    U[Usuários] -->|HTTPS| LB["Balanceador gerenciado e WAF · mesma origem"]
    subgraph SP["São Paulo · capacidade regional"]
        LB -->|"arquivos Angular"| F["Frontend estático · 2 réplicas mínimas"]
        LB -->|"login e lançamento"| E["Lançamentos · 2 réplicas mínimas"]
        LB -->|"D-1 e período"| C["Consolidado · 2 réplicas mínimas"]
        C -->|"HTTPS privado e identidade M2M"| E
        subgraph D["Dois deployments PostgreSQL HA isolados"]
            EP[("Principal Lançamentos · zona A")]
            ER[("Standby Lançamentos · zona B")]
            CP[("Principal Consolidado · zona A")]
            CR[("Standby Consolidado · zona B")]
            EP <-->|"replicação síncrona e promoção"| ER
            CP <-->|"replicação síncrona e promoção"| CR
        end
        E -->|"conexão privada TLS"| EP
        C -->|"conexão privada TLS e lease do scheduler"| CP
        EP --> B["Backups criptografados e PITR por banco"]
        CP --> B
        E --> O["Logs, métricas e alertas privados"]
        C --> O
    end
```

- **Borda e réplicas.** O balanceador termina HTTPS e direciona a origem comum para o frontend e as rotas públicas. A AWS distribui tarefas privadas do ECS/Fargate entre duas zonas. No Google Cloud, Cloud Run usa serviços regionais com duas instâncias mínimas cada e posicionamento gerenciado pelo provedor. Ensaiar perda de uma zona e verificar a capacidade remanescente. Escalar cada backend de forma independente, respeitando pool e capacidade do banco. [Critérios de escala](technology-architecture.md#escalabilidade-e-cache).
- **Rede.** Na AWS, NAT por zona para saída das tarefas privadas e descoberta privada para a comunicação M2M. No Google Cloud, Direct VPC egress e Private Google Access para acesso privado à URL do serviço e ao banco por IP privado. A borda encaminha apenas rotas permitidas e as chamadas de serviço exigem escopo de aplicativo. [Rede privada do Cloud Run](https://docs.cloud.google.com/run/docs/securing/private-networking), [rede de tarefas Fargate](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/fargate-task-networking.html).
- **Persistência.** Um RDS PostgreSQL Multi-AZ com standby ou um Cloud SQL PostgreSQL HA por serviço. Dimensionar e restaurar cada um separadamente. Se o principal falhar, o serviço gerenciado promove o standby e a aplicação reconecta pelo endpoint gerenciado. Requisições em andamento podem falhar. Escritas repetidas mantêm a chave original, e o scheduler continua a partir da primeira data pendente. [RDS Multi-AZ](https://aws.amazon.com/rds/postgresql/pricing/), [Cloud SQL HA](https://cloud.google.com/sql/docs/postgres/high-availability).
- **Scheduler.** Proposta de lease no banco do Consolidado, com expiração, renovação e versão crescente, verificada na transação de persistência para impedir avanço por executor antigo. Nenhuma transação fica aberta durante chamadas REST. Após reconexão ou troca de líder, reavaliar o bloqueio persistente e o próximo dia, repetir fechamento e escrita idempotentes e interromper em divergência. Ensaiar pausas de processo e perda de sessão. O scheduler local continua com apenas um executor.
- **Recuperação.** Backups automáticos diários, retenção de 35 dias e PITR de 7 dias como premissas do cenário cotado. Ensaiar restauração trimestral em instâncias novas, verificar calendário, integridade, último lançamento e saldos antes de reabrir gravações. Eventuais cópias em outra região dependem de requisitos de continuidade e residência. O custo base cobre uma região e duas zonas, sem recuperação de desastre regional.

| Incidente | RPO / RTO propostos | Justificativa e condição |
|---|---|---|
| Falha isolada de uma zona | RPO 0 para commits confirmados sob replicação síncrona. RTO ≤ 5 min. | A perda de zona requer promoção, detecção e reconexão. Medir em ensaio de falha. Transações sem resposta exigem reconciliação pela chave. |
| Corrupção lógica que exige PITR | RPO ≤ 15 min e RTO ≤ 4 h | Usar ponto íntegro anterior, restaurar banco separado e validar o histórico. Metas dependem da identificação da corrupção, da existência de logs recuperáveis e do volume. |
| Falha regional | RPO/RTO a definir | Continuidade exige decisão de residência, cópia fora da região e testes adicionais. |

Esta referência é uma proposta a ser validada. [Dimensionamento e custo](../04-delivery-planning/cost-estimation.md), [segurança produtiva](../07-operations-and-security/production-security.md), [restrições do ADR-015](../08-architecture-governance/decisions/015-temporary-local-demo-vulnerability-acceptance.md).
