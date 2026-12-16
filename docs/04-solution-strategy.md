# 04 — Solution Strategy and Target Architecture

## 1. Application Architecture

### Architectural Style

Para o projeto foram considerados os seguintes estilos arquiteturais:

| Alternativa | Benefícios | Limitações |
|-------------|------------|------------|
|Monolito modular|Simplicidade de desenvolvimento e operação.|Menor isolamento de falhas entre funcionalidades no mesmo processo.|
|Serviços independentes|Isolamento de falhas e escalabilidade independente.|Maior complexidade de integração e operação.|
|Arquitetura orientada a eventos (EDA)|Desacoplamento temporal e processamento assíncrono.|Consistência eventual, tratamento de duplicidade e recuperação.|
|SOA|Reutilização e integração de capacidades.|Pode introduzir mecanismos de governança e integração desproporcionais ao projeto.|

A alternativa SOA é descartada, seguindo o que preconiza a AP-003 e dadas as limitações consideradas. 

A arquitetura orientada a eventos não é recomendada para ser a base do projeto, porque a consistência eventual pode adicionar complexidade desnecessariamente para as regras de negócio BR-002, BR-004 e BR-009. Porém ela pode ser importante na solução da BR-005.

Tanto o abordagens de Monolito como de Serviços independentes tem boa aderencia aos principios arquiteturais, mas dada a NFR-001, a arquitetura de Serviços independentes se mostra mais adequada para ser a base do projeto.

### Architectural Units

| ID | Unit | Responsibility | Domain | Deployment |
|---|---|---|---|---|
|AU-001|Serviço de lançamentos|Controle dos lançamentos e encerramento dos dias financeiros|Lançamentos|Independente|
|AU-002|Serviço consolidado|Saldo consolidado e relatórios|Consolidado|Independente|
|AU-003|Módulo de usuários|Gerenciamento de usuários, autenticação e emissão de tokens JWT|Usuários|Integrado ao Serviço de lançamentos|
|AU-004|Frontend|Interface com o Usuário|Frontend|Independente|

### Architecture Diagrams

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

## 2. Data Architecture

### Data Model and Ownership

| Entity | Main Attributes | Owner | Integrity Rules |
|---|---|---|---|
|Lançamento|Id,user,date,creation_date,value (decimal positivo ou negativo),nature (CREDITO ou DEBITO),description |Lançamentos|BR-001, BR-002, BR-004|
|User|Id,nome,email,login,password_hash,perfil (FUNCIONARIO, CONTADOR, GESTOR)|Usuários|BR-006, BR-008|
|Consolidado|Id, date, saldo, saldo anterior, créditos, débitos|Consolidado|BR-003, BR-005, BR-009, BR-010, BR-011, BR-012|
|FinancialDay|date, status (OPEN ou CLOSED), closed_at|Lançamentos|BR-002, BR-004, BR-005, BR-009, BR-010|

### Persistence Strategy

| Estratégia | Benefício | Trade-off |
|------------|-----------|-----------|
|Banco compartilhado|Simplicidade e facilidade de consulta.|Acoplamento de dados e infraestrutura compartilhada.|
|Bancos independentes com REST|Propriedade de dados bem definida.|Dependência temporal nas chamadas síncronas.|
|Bancos independentes com mensageria|Desacoplamento temporal.|Maior complexidade operacional e consistência eventual.|

Seguindo a mesma linha e argumentos do estitlo arquitetural, O padrão escolhido é Bancos independentes com REST.

Entre as opções com estas características o PostgreSQL foi escolhido por ser bem estabelecido no mercado, possuir boa comunidade, ser gratuito e open source.

Inicialmente, será utilizada uma única instância do PostgreSQL, contendo dois bancos de dados logicamente independentes, com credenciais e permissões específicas para cada serviço.

Essa abordagem simplifica o deployment, preservando a propriedade dos dados, mas mantém um ponto compartilhado de falha na infraestrutura de persistência.

## 3. Integration and Resilience

### Communication Strategy

| Source | Destination | Purpose | Communication Mechanism | Sync/Async |
|---|---|---|---|---|
|Frontend|Módulo de Usuários|Autenticar usuário e obter JWT|HTTP/REST|Sync|
|Módulo de Usuários|PostgreSQL — Lançamentos|Consultar ou gerenciar usuários|PostgreSQL Protocol|Sync|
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
|Frontend|Módulo de Usuários|Gerenciar usuários|HTTP/REST + JWT|Sync|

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
|FR-005|GET|/api/v1/financial-entries|Recuperar Lançamentos de hoje|200, 204|400, 401, 403|
|FR-003, FR-006|GET|/api/v1/financial-entries/{date}|Recuperar lançamentos de um dia|200|400, 401, 403, 409|
|FR-004|GET|/api/v1/financial-balance/report/d1|Saldo consolidado D-1|200|400, 401, 403, 404|
|FR-005|GET|/api/v1/financial-balance/report/preliminary|Saldo preliminar do dia atual|200|400, 401, 403, 404, 503|
|FR-004|GET|/api/v1/financial-balance/report/period|Saldo consolidado por período|200, 204|400, 401, 403|
|FR-007|POST|/api/v1/user|Criar/Atualizar Usuário|201|400, 401, 403|
|FR-007|GET|/api/v1/user/{id}|Recuperar um Usuário|200|400, 401, 403, 404|
|FR-007|DELETE|/api/v1/user/{id}|Remover um Usuário|200|400, 401, 403|
|FR-008|POST|/api/v1/user/login|Autenticar usuário e emitir JWT|200|400, 401|
|BR-005, BR-009|PUT|/internal/v1/financial-days/{date}/closure|Encerrar dia financeiro de forma idempotente|200|400, 401, 403, 409, 503|
|FR-003|POST|/internal/v1/auth/token|Emitir JWT para autenticação entre serviços|200|400, 401, 403|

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
| HTTP Connection Timeout | 500 ms |
| Daily Report Client Timeout | 2 s |
| Daily Report Processing Budget | 1,5 s |
| Internal Consolidation Request Timeout | 5 s |
| Database Lock Timeout | 1 s |
| Consolidation Retry | 2 retentativas, após 5 e 15 segundos |
| Pending Consolidation Check | 60 segundos |

Os valores são configuráveis e deverão ser revisados conforme os resultados dos testes de performance e observabilidade.

Timeouts de comunicação não implicam necessariamente no cancelamento da operação processada pelo servidor. Retentativas de escrita deverão preservar a chave de idempotência.

## 5. Technology Architecture

| Category | Technology | Justification |
|----------|------------|---------------|
| Programming Language | Java 21 (LTS) | Maturidade, produtividade e domínio técnico. |
| Application Framework | Spring Boot | Agilidade no desenvolvimento de aplicações e serviços independentes. |
| Build and Dependency Management | Maven Wrapper | Gerenciamento de dependências e builds reproduzíveis. |
| Persistence | PostgreSQL | Integridade transacional, consistência e suporte a operações financeiras. |
| Data Access | Spring Data JPA / Hibernate | Simplificação da persistência e do desenvolvimento. |
| Database Migration | Flyway | Versionamento e evolução controlada do banco de dados. |
| Concurrency Control | PostgreSQL Pessimistic Locking | Controle transacional da concorrência entre lançamentos e encerramento de dias financeiros. |
| Frontend Framework | Angular | Desenvolvimento de interfaces componentizadas e integração com APIs REST. |
| Service Communication | HTTP/REST + JSON | Simplicidade, interoperabilidade e baixo acoplamento tecnológico. |
| Internal Communication | Java Method Invocation | Comunicação direta entre componentes do mesmo processo. |
| Task Scheduling | Spring Scheduling | Agendamento da consolidação diária sem infraestrutura adicional. |
| Authentication and Security | Spring Security / JWT RS256 / RBAC | Autenticação, validação distribuída de tokens e autorização baseada em perfis. |
| API Documentation | OpenAPI 3 / Springdoc | Documentação, publicação e exploração dos contratos das APIs. |
| Unit Testing | JUnit 5 / Mockito | Validação isolada das regras de negócio. |
| Integration Testing | Testcontainers | Validação utilizando dependências reais em ambientes isolados. |
| Performance Testing | k6 | Validação dos requisitos de carga e percentual de perda. |
| Containerization | Docker | Padronização e isolamento dos ambientes de execução. |
| Local Deployment | Docker Compose | Provisionamento simplificado da solução e suas dependências. |
| CI/CD | GitHub Actions | Automação de builds e testes integrada ao repositório. |
| Logging | SLF4J / Logback | Registro e diagnóstico de eventos operacionais. |
| Health Monitoring | Spring Boot Actuator | Monitoramento da saúde dos serviços. |
| Metrics | Micrometer / Prometheus | Coleta e monitoramento de métricas operacionais. |
| Dashboards | Grafana | Visualização de métricas e diagnóstico de desempenho. |

### Deployment

| Componente | Runtime | Infraestrutura |
|------------|---------|----------------|
| API de lançamentos e usuários | JVM | Container Docker |
| API de saldo consolidado | JVM | Container Docker |
| Frontend | Angular / Navegador | Container Docker com servidor HTTP |
| Banco de lançamentos e usuários | PostgreSQL | Instância PostgreSQL compartilhada |
| Banco de saldo consolidado | PostgreSQL | Instância PostgreSQL compartilhada |

O ambiente demonstrativo será provisionado através do Docker Compose, utilizando uma instância de cada aplicação e uma instância PostgreSQL com volume persistente e dois bancos de dados independentes.

Em produção, os serviços deverão permitir escalabilidade horizontal e vertical de forma independente.

Inicialmente, considera-se um mínimo de duas instâncias do Serviço de Lançamentos e uma instância do Serviço Consolidado.

Os valores de 20% e 80% de utilização sustentada de memória serão considerados referências iniciais para operações de redução e expansão de capacidade, juntamente com métricas de CPU, latência, Garbage Collection e taxa de erros.

A escalabilidade automática, o balanceamento de carga entre réplicas e a alta disponibilidade da persistência são características previstas para produção, não obrigatórias no ambiente demonstrativo.

### Operational Strategy

#### Security

- Autenticação baseada em JWT com assinatura assimétrica RS256.
- Emissão de tokens e gerenciamento de perfis centralizados no módulo de usuários.
- Validação local de assinatura, emissor, audiência, validade e permissões em cada serviço.
- Autorização baseada em RBAC através do Spring Security.
- Autenticação entre serviços utilizando identidade e permissões específicas.
- Armazenamento de senhas utilizando BCrypt.
- Utilização de credenciais específicas para cada banco de dados, seguindo o princípio do menor privilégio.
- Restrição das permissões de atualização e exclusão de registros financeiros imutáveis.
- Armazenamento de credenciais e chaves privadas fora do repositório.
- Utilização de HTTPS em ambientes de produção.
- Prevenção da exposição de informações sensíveis, senhas e tokens nos logs.

Inicialmente, os tokens de usuários terão validade de 15 minutos. O logout será realizado pelo cliente mediante descarte do token.

Alterações de perfil e desativações de usuários poderão produzir efeitos sobre tokens emitidos anteriormente somente após sua expiração. Revogação imediata, refresh tokens e rotação automatizada de chaves são possibilidades de evolução.

#### Observability

- Logs estruturados utilizando SLF4J e Logback.
- Rastreabilidade das requisições através de Correlation ID.
- Monitoramento da saúde dos serviços através do Spring Boot Actuator.
- Coleta de métricas utilizando Micrometer e Prometheus.
- Visualização de indicadores operacionais através do Grafana.

Principais indicadores:

| Metric | Purpose |
|--------|---------|
| Request Rate | Monitorar o volume de requisições por serviço. |
| Request Error Rate | Identificar falhas nas operações e integrações. |
| Request Latency (p50, p95, p99) | Avaliar o desempenho das APIs. |
| CPU Usage | Monitorar o consumo de processamento. |
| Memory Usage | Monitorar o consumo de memória e orientar decisões de escalabilidade. |
| Consolidation Duration | Monitorar o tempo de processamento da consolidação. |
| Consolidation Failures | Identificar falhas no fechamento diário. |
| Pending Consolidations | Identificar dias financeiros ainda não consolidados. |
| Consolidation Divergences | Identificar inconsistências nos resultados financeiros. |

#### Resilience and Recovery

- Execução independente dos serviços de lançamentos e consolidado.
- Persistência durável das informações financeiras.
- Recuperação automática das consolidações pendentes após indisponibilidade.
- Processamento cronológico dos dias pendentes.
- Retentativas limitadas para falhas transitórias durante a consolidação.
- Prevenção de duplicidade através de mecanismos de idempotência e restrições de integridade no banco de dados.
- Interrupção das consolidações subsequentes quando identificadas divergências financeiras.
- Previsão de backups periódicos e procedimentos de restauração para ambientes de produção.
- Controle transacional do encerramento dos dias financeiros.
- Verificação periódica de consolidações pendentes.
- Validação local de tokens para evitar dependências adicionais durante consultas de relatórios.
- Configuração de timeouts específicos por operação.

#### Scalability

- Escalabilidade horizontal independente dos serviços.
- Priorização da disponibilidade do serviço de lançamentos.
- Monitoramento de memória, CPU, latência e taxa de erros para orientar operações de escalabilidade.
- Revisão das políticas de escalabilidade com base em evidências operacionais e testes de performance.
- Avaliação da capacidade dos bancos de dados conforme a evolução da demanda.

#### Continuous Integration and Delivery

- Automação de builds e testes através do GitHub Actions.
- Validação das alterações antes da integração à branch principal.
- Padronização dos ambientes de execução através de imagens Docker.
- Provisionamento do ambiente local através do Docker Compose.

#### Implementation Scope

A implementação priorizará os mecanismos necessários para atender aos requisitos obrigatórios do desafio.

Mecanismos avançados de escalabilidade automática, alertas, alta disponibilidade, gerenciamento de segredos e recuperação de desastres serão considerados na arquitetura de produção, podendo não estar presentes no ambiente demonstrativo.

As funcionalidades efetivamente implementadas e as limitações serão registradas na documentação final.

## 6. Architecture Decisions

| ID | Decision | Alternative | Rationale | Trade-off | Drivers |
|----|----------|-------------|-----------|-----------|---------|
| ADR-001 | Arquitetura baseada em serviços independentes. | Monolito modular, EDA como estilo predominante e SOA. | Permitir isolamento de falhas e escalabilidade independente dos serviços de lançamentos e consolidado. | Maior complexidade de integração, implantação e operação. | NFR-001, NFR-002, AP-001, AP-003 |
| ADR-002 | Integrar o módulo de usuários ao serviço de lançamentos. | Serviço de identidade independente ou provedor externo. | Reduzir a quantidade de unidades de deployment e a complexidade operacional. | Compartilhamento de recursos computacionais e do ciclo de implantação. | FR-008, AP-001, AP-003 |
| ADR-003 | Utilizar bancos logicamente independentes por serviço em uma instância PostgreSQL compartilhada no ambiente demonstrativo. | Banco compartilhado ou instâncias dedicadas. | Preservar a propriedade dos dados sem aumentar desnecessariamente a infraestrutura. | Compartilhamento dos recursos e do domínio de falha da instância PostgreSQL. | NFR-001, NFR-004, AP-001, AP-003 |
| ADR-004 | Utilizar PostgreSQL como tecnologia de persistência. | Outros bancos relacionais ou bancos NoSQL. | Suporte a transações, precisão decimal, restrições de integridade, maturidade e ausência de custos de licenciamento do software. | Acoplamento aos recursos e características da tecnologia selecionada. | NFR-004, AP-002, AP-003, AP-005 |
| ADR-005 | Utilizar comunicação HTTP/REST entre os serviços. | Mensageria e comunicação orientada a eventos. | Reduzir a complexidade de integração e evitar infraestrutura adicional. A direção da dependência permite preservar a disponibilidade dos lançamentos. | Dependência temporal do consolidado em relação ao serviço de lançamentos e necessidade de mecanismos de recuperação. | NFR-001, BR-005, AP-003 |
| ADR-006 | Calcular e persistir previamente os saldos consolidados. | Calcular o saldo a cada requisição de consulta. | Reduzir processamento redundante, movimentação de dados e latência das consultas. | Necessidade de processamento periódico e mecanismos de recuperação. | NFR-002, NFR-003, BR-003, AP-002 |
| ADR-007 | Manter os registros de lançamentos imutáveis. | Permitir alterações e exclusões de lançamentos. | Preservar a integridade e a rastreabilidade das movimentações financeiras. | Correções de lançamentos exigirão mecanismos compensatórios ou evolução das regras de negócio. | BR-004, NFR-004, AP-005 |
| ADR-008 | Utilizar agendamento interno com execução diária e verificação periódica de consolidações pendentes. | Agendador externo ou mensageria. | Garantir processamento e recuperação sem infraestrutura adicional. | Necessidade de controlar concorrência, idempotência e execução do scheduler em múltiplas réplicas. | BR-005, BR-009, BR-012, AP-003 |
| ADR-009 | Processar consolidações pendentes em ordem cronológica. | Processamento paralelo e independente dos dias pendentes. | Preservar a dependência entre o saldo anterior e o saldo do dia processado. | Maior tempo de recuperação quando houver muitos dias pendentes. | BR-003, BR-005, NFR-004, AP-005 |
| ADR-010 | Utilizar Java 21 e Spring Boot. | Outros ecossistemas de desenvolvimento backend. | Aproveitar a experiência técnica existente, a maturidade do ecossistema e os recursos disponíveis para desenvolvimento, segurança, persistência e observabilidade. | Dependência do ecossistema Java e consumo de recursos da JVM. | AP-003 |
| ADR-011 | Utilizar Docker Compose para execução local. | Kubernetes ou provisionamento manual. | Simplificar a reprodução do ambiente pelo avaliador e reduzir a complexidade operacional. | Ausência de mecanismos nativos avançados de orquestração e escalabilidade automática. | AP-003 |
| ADR-012 | Utilizar JWT com assinatura assimétrica e RBAC, com validação local em cada serviço. | Sessões centralizadas ou consulta remota de permissões. | Reduzir latência, dependências temporais e operações redundantes de autorização. | Alterações de permissões podem não produzir efeitos imediatos sobre tokens já emitidos. | FR-008, FR-009, NFR-002, NFR-003, AP-001, AP-002 |
| ADR-013 | Utilizar controle transacional para encerramento do dia financeiro. | Delay associado ao timeout das requisições. | Garantir que movimentações válidas sejam consideradas no saldo consolidado. | Necessidade de gerenciamento de estados e controle de concorrência. | BR-002, BR-004, BR-009, NFR-004, AP-005 |
| ADR-014 | Utilizar identidade de serviço para comunicação Machine-to-Machine. | Compartilhamento de credenciais de usuários ou endpoints internos sem autenticação. | Restringir as permissões das operações automatizadas de consolidação. | Necessidade de provisionamento e gerenciamento de credenciais de serviço. | FR-003, BR-005, AP-005 |

## 7. Validation Strategy

| Requirement | Scenario | Expected Result | Validation Method |
|-------------|----------|-----------------|-------------------|
| FR-001, FR-002 | Registro de lançamento válido | Lançamento persistido corretamente, respeitando BR-001, BR-002 e BR-004. | Testes unitários e de integração |
| FR-001, FR-002 | Registro de lançamento inválido | Requisição rejeitada sem persistência de dados inconsistentes. | Testes unitários e de integração |
| FR-003, BR-003 | Consolidação diária com créditos e débitos | Saldo calculado corretamente considerando o saldo consolidado anterior. | Testes unitários e de integração |
| FR-003, BR-005, BR-009 | Execução automática da consolidação | Consolidação executada após o encerramento do dia financeiro. | Teste de integração |
| FR-003, BR-011 | Primeira consolidação | Saldo inicial considerado igual a zero. | Teste unitário |
| FR-003, BR-012 | Consolidação de dia sem movimentações | Saldo consolidado gerado mantendo o saldo anterior. | Teste unitário |
| FR-004 | Consulta do consolidado diário | API retorna saldo, saldo anterior, créditos e débitos corretamente. | Teste de integração |
| FR-008 | Autenticação com credenciais válidas e inválidas | Acesso concedido ou negado conforme as credenciais fornecidas. | Teste de integração |
| FR-008 | Acesso a recurso protegido sem autenticação | Requisição rejeitada. | Teste de segurança |
| NFR-001 | Indisponibilidade do serviço de consolidado | Serviço de lançamentos permanece disponível e persiste lançamentos válidos. | Teste de resiliência |
| NFR-002, NFR-003, BR-007 | Pico de 50 requisições por segundo no consolidado | Percentual de requisições perdidas menor ou igual a 5%. | Teste de carga com k6 |
| NFR-004, BR-004 | Tentativa de alteração de informações históricas | Dados históricos permanecem íntegros e inalterados. | Teste de integração |
| NFR-004 | Reexecução da consolidação de um mesmo dia | Ausência de duplicidade ou alteração indevida do saldo consolidado. | Teste de integração |
| BR-005 | Recuperação após indisponibilidade do consolidado | Dias pendentes processados em ordem cronológica, sem perda ou duplicidade de informações. | Teste de resiliência |
| BR-009, BR-010 | Lançamentos próximos ao encerramento do dia financeiro | Informações atribuídas ao dia correto, respeitando o fuso horário configurado. | Testes unitários e de integração |
| FR-009 | Acesso a funcionalidade com perfil autorizado | Operação executada corretamente. | Teste de integração |
| FR-009 | Acesso a funcionalidade com token válido, mas perfil não autorizado | Requisição rejeitada com HTTP 403. | Teste de integração |
| FR-008 | Utilização de token expirado ou com assinatura inválida | Requisição rejeitada com HTTP 401. | Teste de integração |
| FR-004 | Indisponibilidade do módulo de usuários durante consulta com JWT válido | Consulta de saldo consolidado permanece disponível. | Teste de resiliência |
| FR-003, BR-005 | Execução automática utilizando identidade de serviço | Operações internas autorizadas sem depender de usuário autenticado. | Teste de integração |
| BR-002, BR-004, BR-009 | Lançamentos concorrentes ao encerramento do dia financeiro | Nenhuma movimentação válida omitida e nenhum lançamento retroativo admitido. | Teste de integração e concorrência |
| FR-001, FR-002 | Retentativa de lançamento após timeout | Ausência de duplicidade para a mesma chave de idempotência. | Teste de integração |
| BR-005 | Falha transitória de consolidação sem reinicialização do serviço | Consolidação recuperada automaticamente após restabelecimento dos recursos. | Teste de resiliência |
| NFR-004 | Divergência durante reexecução da consolidação | Divergência registrada e consolidações subsequentes bloqueadas. | Teste de integração |
| AP-002, NFR-001, NFR-004 | Lançamentos concorrentes durante a execução do fechamento financeiro | Preservação da integridade dos dados e avaliação do impacto em throughput, latência e contenção de locks. | Teste de carga e concorrência |

### Performance Test Parameters

- **Target:** API de consulta do consolidado diário.
- **Arrival Rate:** 50 requisições por segundo, com taxa de chegada constante.
- **Duration:** 60 segundos.
- **Expected Requests:** 3.000 requisições.
- **Maximum Request Loss:** 5% (150 requisições).
- **Request Timeout:** 2 segundos.
- **Failure Criteria:** Timeouts, falhas de comunicação, respostas HTTP de erro e requisições programadas não executadas.

A duração e o timeout são parâmetros adotados pelo projeto para validação, não exigências explícitas do desafio.

### Test Execution and Evidence

- Testes unitários utilizando JUnit e Mockito.
- Testes de integração utilizando JUnit e Testcontainers.
- Testes de resiliência utilizando Docker Compose.
- Testes de performance utilizando k6.
- Execução automatizada dos testes unitários e de integração através do GitHub Actions.
- Registro dos resultados, métricas, evidências e limitações identificadas durante a validação.

Os requisitos classificados como Could serão validados caso sejam implementados.

## 8. References

- [Business Architecture and Requirements](requirements/requirements.md)
- [Architecture Vision](business/architecture-vision.md)
- [Context and Scope](03-context-and-scope.md)
- [Architecture Principles](../architecture/principles/README.md)