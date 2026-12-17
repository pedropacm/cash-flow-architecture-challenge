# Architecture Diagrams


#### Contexto do sistema (C4)

```mermaid
flowchart LR
    employee["Funcionário"] -->|"Registra créditos e débitos"| system["Sistema de Fluxo de Caixa"]
    accountant["Contador"] -->|"Registra lançamentos e consulta saldos"| system
    manager["Gestor"] -->|"Consulta saldos"| system
```

#### Contêineres (C4)

```mermaid
flowchart LR
    users["Funcionário, Contador e Gestor"] -->|"HTTP, mesma origem"| web
    subgraph system["Sistema de Fluxo de Caixa"]
        web["Frontend · Angular / Nginx"]
        entries["Serviço de Lançamentos · Spring Boot<br/>Inclui o módulo de usuários"]
        consolidation["Serviço Consolidado · Spring Boot<br/>Inclui o agendador"]
        subgraph postgres["Instância PostgreSQL"]
            edb[("Banco de lançamentos")]
            cdb[("Banco de consolidados")]
        end
        web -->|"REST: login e lançamentos"| entries
        web -->|"REST: relatórios + JWT"| consolidation
        consolidation -->|"REST: autenticação M2M, fechamento e leitura"| entries
        entries --> edb
        consolidation --> cdb
    end
```

## Sequências

### Criar lançamento

```mermaid
sequenceDiagram
    actor U as Funcionário ou contador
    participant F as Angular e proxy Nginx
    participant E as Lançamentos e Spring Security
    participant D as PostgreSQL de Lançamentos
    U->>F: Confirma crédito ou débito
    F->>E: POST /api/v1/financial-entry com JWT e Idempotency-Key
    E->>E: Valida JWT, perfil e entrada
    E->>D: Inicia transação e busca chave do usuário
    alt Chave já utilizada
        D-->>E: Registro original
        E-->>F: 201 com registro original ou 409 se conteúdo divergir
    else Novo lançamento
        E->>D: Garante dia e obtém lock compartilhado por data
        E->>E: Revalida vigência e horário após lock
        alt Dia indisponível ou timeout do lock
            E-->>F: 409 se dia fechou ou 503 em timeout
        else Dia aberto
            E->>D: Insere valor decimal, chave, autor e horário em uma transação
            Note over E,D: Restrição de unicidade permite replay concorrente idêntico
            D-->>E: Commit e liberação do lock
            E-->>F: 201 e Location
        end
    end
    opt Falha transitória com resultado incerto
        Note over U,F: Retentativa do mesmo conteúdo mantém a chave
    end
```

### Fechar, consolidar e consultar

```mermaid
sequenceDiagram
    participant C as Consolidado e scheduler
    participant E as Lançamentos
    participant D as PostgreSQL de Lançamentos
    participant B as PostgreSQL de Consolidado
    actor U as Contador ou gestor via Nginx
    loop Diariamente e na recuperação periódica
        C->>B: Identifica próximo dia pendente e verifica bloqueio
        C->>E: POST /internal/v1/auth/token com identidade M2M
        E-->>C: JWT de serviço com escopos
        C->>E: PUT /internal/v1/financial-days/{date}/closure
        E->>D: Lock exclusivo aguarda transações admitidas e fecha dia
        D-->>E: Commit, inclusive em dia vazio
        E-->>C: Confirma dia fechado
        C->>E: GET /api/v1/financial-entries/{date} com escopo de leitura
        E->>D: Consulta movimentos imutáveis de dia fechado
        E-->>C: Movimentos ou 409 para dia aberto
        alt Falha transitória
            Note over C,E: Chamadas limitadas a 5 s e até 2 retentativas em 5 e 15 s
            Note over C,B: Se esgotar, mantém dia pendente para recuperação posterior
        else Dados disponíveis
            C->>B: Inicia transação, bloqueia progresso e lê saldo anterior
            C->>C: Calcula saldo com BigDecimal
            C->>B: Insere se necessário e valida o saldo persistido
            alt Divergência em replay
                C->>B: Registra bloqueio persistente para os dias seguintes
            else Saldo validado
                C->>B: Prossegue em ordem cronológica
            end
        end
    end
    U->>C: GET D-1 ou período com JWT
    C->>C: Valida assinatura e perfil localmente
    C->>B: Lê saldo persistido
    C-->>U: Relatório por dia
```

Os dois backends têm transações locais curtas. A emissão M2M, as chamadas REST e a espera entre tentativas ocorrem fora da transação de persistência do Consolidado. [Contratos e políticas](../integration-and-api-strategy.md), [deployment proposto](../deployment-architecture.md).
