# Integration and API Strategy

### Communication Strategy

| Source | Destination | Purpose | Communication Mechanism | Sync/Async |
|---|---|---|---|---|
|Frontend|Módulo de Usuários|Autenticar usuário e obter JWT|HTTP/REST|Sync|
|Módulo de Usuários|PostgreSQL — Lançamentos|Consultar credenciais e perfis|PostgreSQL Protocol|Sync|
|Frontend|Serviço de Lançamentos|Criar ou consultar lançamentos|HTTP/REST + JWT|Sync|
|Serviço de Lançamentos|Spring Security local|Validar token e permissões|In-process|Sync|
|Serviço de Lançamentos|PostgreSQL — Lançamentos|Controlar dias financeiros e persistir ou consultar lançamentos|PostgreSQL Protocol|Sync|
|Internal Scheduler|Serviço Consolidado|Disparar consolidação diária|In-process (Scheduled Trigger)|Sync|
|Internal Scheduler|Serviço Consolidado|Identificar consolidações pendentes|In-process (Startup/Periodic Trigger)|Sync|
|Serviço Consolidado|Módulo de Usuários|Obter token de serviço para operações internas|HTTP/REST|Sync|
|Serviço Consolidado|Serviço de Lançamentos|Solicitar encerramento do dia financeiro|HTTP/REST + Service JWT|Sync|
|Serviço Consolidado|Serviço de Lançamentos|Consultar movimentações financeiras do dia|HTTP/REST + Service JWT|Sync|
|Serviço Consolidado|PostgreSQL — Consolidado|Persistir ou consultar saldo consolidado|PostgreSQL Protocol|Sync|
|Frontend|Serviço Consolidado|Consultar relatórios financeiros|HTTP/REST + JWT|Sync|
|Serviço Consolidado|Spring Security local|Validar token e permissões|In-process|Sync|

### Consolidation and Failure Recovery

O Serviço de Lançamentos é a fonte da verdade para as movimentações financeiras. Seus registros são imutáveis, independentemente da existência de saldo consolidado. A criação de novos lançamentos não depende da disponibilidade do Serviço Consolidado.

#### Financial Day Closure

O Serviço de Lançamentos será responsável pelo controle do estado dos dias financeiros, classificados como OPEN ou CLOSED.

A criação de um lançamento deverá ocorrer dentro de uma transação que obtenha um lock compartilhado sobre o respectivo dia financeiro. Após adquirir o lock, o serviço deverá validar o estado do dia e a sua vigência, considerando o horário atual e o fuso horário configurado.

A operação de encerramento deverá obter um lock exclusivo sobre o mesmo dia financeiro, aguardando a conclusão das transações de lançamento previamente admitidas antes de alterar seu estado para CLOSED.

Cada data financeira possuirá um registro único, criado de forma concorrente segura, inclusive para dias sem movimentações.

O encerramento não poderá ocorrer antes do término do dia financeiro. Lançamentos admitidos após a mudança de dia não poderão utilizar datas retroativas.

Como os locks são específicos por data financeira, o encerramento de um dia anterior não deverá bloquear os lançamentos do dia vigente.

As transações deverão ser mantidas curtas, sem realizar chamadas a serviços externos enquanto houver locks adquiridos.

A estratégia de concorrência será avaliada através de testes de carga, considerando throughput, latência, tempo de espera por locks e utilização do pool de conexões.

Caso sejam identificados problemas de contenção, mecanismos alternativos, como PostgreSQL Advisory Locks, poderão ser avaliados, preservando as garantias de integridade financeira.

#### Daily Consolidation

A partir da 0h local, o Serviço Consolidado deverá:

1. Identificar o próximo dia financeiro pendente.
2. Solicitar seu encerramento ao Serviço de Lançamentos.
3. Consultar as movimentações após a confirmação do encerramento.
4. Recuperar o saldo consolidado anterior, considerando zero no primeiro dia de operação.
5. Calcular e persistir o saldo consolidado.
6. Validar o resultado persistido antes de prosseguir para o próximo dia.

O saldo consolidado deverá conter a data financeira, o saldo anterior, o saldo atual e os totais de créditos e débitos.

A data de início da operação financeira deverá ser configurada explicitamente e mantida estável após a inicialização do sistema.

#### Failure Recovery

Na inicialização e a cada 60 segundos, o Serviço Consolidado deverá verificar a existência de dias pendentes de consolidação.

Dias pendentes serão processados sequencialmente, do mais antigo para o mais recente.

Falhas transitórias poderão gerar até duas retentativas adicionais, após intervalos iniciais de 5 e 15 segundos. Após o esgotamento das tentativas, a falha deverá ser registrada e o dia permanecerá pendente.

O encerramento e a consolidação deverão ser idempotentes. A restrição UNIQUE sobre a data financeira e a utilização de INSERT ... ON CONFLICT DO NOTHING impedirão a duplicidade dos registros consolidados.

Caso um registro consolidado já exista, seu conteúdo deverá ser comparado com o resultado calculado.

Divergências deverão ser registradas de forma persistente e impedir consolidações subsequentes até a resolução do problema.

O ambiente demonstrativo utilizará uma única instância executora do scheduler. A execução simultânea do scheduler em múltiplas réplicas exigirá coordenação distribuída.

A garantia de integridade será baseada no controle transacional, e não em delays associados aos timeouts das requisições.


## 4. API Design and Management

| Requirement | Method | Endpoint | Responsibility | Success | Errors |
|---|---|---|---|---|---|
|FR-001, FR-002|POST|/api/v1/financial-entry|Criar um lançamento|201|400, 401, 403, 409, 503|
|FR-001, FR-002|GET|/api/v1/financial-entry/{id}|Recuperar um Lançamento|200|400, 401, 403, 404|
|FR-003|GET|/api/v1/financial-entries/{date}|Recuperar lançamentos de um dia fechado, rota M2M fora do proxy|200|400, 401, 403, 409|
|FR-004|GET|/api/v1/financial-balance/report/d1|Saldo consolidado D-1|200|400, 401, 403, 404|
|FR-004|GET|/api/v1/financial-balance/report/period|Saldo consolidado por período|200, 204|400, 401, 403|
|FR-008|POST|/api/v1/user/login|Autenticar usuário e emitir JWT|200|400, 401|
|BR-005, BR-009|PUT|/internal/v1/financial-days/{date}/closure|Encerrar dia financeiro de forma idempotente|200|400, 401, 403, 409, 503|
|FR-003|POST|/internal/v1/auth/token|Emitir JWT para autenticação entre serviços|200|400, 401, 403|

Os contratos OpenAPI são gerados pelos backends em `/v3/api-docs`. FR-005 a FR-007 não foram implementados. A autorização por perfil cobre os fluxos entregues. A consulta de movimentos para consolidação tem prefixo `/api/v1` e acesso exclusivo ao escopo M2M de leitura, fora da allowlist do Nginx. [Lançamentos](../05-implementation/financial-entries.md#api-behavior), [Consolidado](../05-implementation/consolidation.md#reports).

### API Policies

- **Versioning:** Versionamento através da URI.
- **Authentication:** JWT com assinatura assimétrica RS256.
- **Authorization:** RBAC baseado nos perfis presentes no JWT, com validação local em cada serviço.
- **Service Authentication:** Utilização de identidade de serviço com permissões específicas para comunicação Machine-to-Machine (M2M).
- **Token Expiration:** Validade inicial de 15 minutos para tokens de usuários.
- **Data Format:** JSON com encoding UTF-8.
- **Error Handling:** Padronização conforme RFC 9457.
- **Documentation:** OpenAPI 3 e Swagger UI.
- **Security:** Comunicação através de HTTPS em produção e restrição de acesso às APIs internas.
- **Idempotency:** Utilização de Idempotency-Key na criação de lançamentos, com controle persistente por usuário e operação. A reutilização da chave com conteúdo divergente deverá ser rejeitada.
- **Observability:** Correlation ID, métricas de latência e taxa de erros.

#### Timeout and Retry Policies

| Operation | Initial Configuration |
|---|---|
| Conexão HTTP do cliente M2M | 500 ms |
| Timeout do cliente no cenário de carga D-1 | 2 s |
| Orçamento de processamento interno D-1 | 1,5 s (critério de avaliação, sem deadline no servidor) |
| Internal Consolidation Request Timeout | 5 s |
| Database Lock Timeout | 1 s |
| Consolidation Retry | 2 retentativas, após 5 e 15 segundos |
| Pending Consolidation Check | 60 segundos |

Os valores são configuráveis e deverão ser revisados conforme os resultados dos testes de performance e observabilidade.

Timeouts de comunicação não implicam necessariamente no cancelamento da operação processada pelo servidor. Retentativas de escrita deverão preservar a chave de idempotência.
