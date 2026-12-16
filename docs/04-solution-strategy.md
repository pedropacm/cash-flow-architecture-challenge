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
|AU-001|Serviço de lançamentos|Controle dos lançamentos|Lançamentos|Independente|
|AU-002|Serviço consolidado|Saldo consolidado e relatórios|Consolidado|Independente|
|AU-003|Módulo de usuários|Gerenciamento de Usuários|Usuários|Integrado ao Serviço de lançamentos|
|AU-004|Frontend|Interface com o Usuário|Frontend|Independente|

### Architecture Diagrams

<!-- C4 System Context e Container Diagram.
Podem ser gerados pelo Codex a partir das decisões registradas. -->

## 2. Data Architecture

### Data Model and Ownership

| Entity | Main Attributes | Owner | Integrity Rules |
|---|---|---|---|
|Lançamento|Id,user,date,creation_date,value (decimal positivo ou negativo),nature (CREDITO ou DEBITO),description |Lançamentos|BR-001, BR-002, BR-004|
|User|Id,nome,email,login,senha,perfil (FUNCIONARIO, CONTADOR, GESTOR)|Usuários|BR-006, BR-008|
|Consolidado|Id, date, saldo, saldo anterior, créditos, débitos|Consolidado|BR-003, BR-005, BR-009, BR-010, BR-011, BR-012|

### Persistence Strategy

| Estratégia | Benefício | Trade-off |
|------------|-----------|-----------|
|Banco compartilhado|Simplicidade e facilidade de consulta.|Acoplamento de dados e infraestrutura compartilhada.|
|Bancos independentes com REST|Propriedade de dados bem definida.|Dependência temporal nas chamadas síncronas.|
|Bancos independentes com mensageria|Desacoplamento temporal.|Maior complexidade operacional e consistência eventual.|

Seguindo a mesma linha e argumentos do estitlo arquitetural, O padrão escolhido é Bancos independentes com REST.

Entre as opções com estas características o PostgreSQL foi escolhido por ser bem estabelecido no mercado, possuir boa comunidade, ser gratuito e open source.

## 3. Integration and Resilience

### Communication Strategy

| Source | Destination | Purpose | Communication Mechanism | Sync/Async |
|---|---|---|---|---|
|Frontend|Serviço de Lançamentos|Criar Lançamento|HTTP/REST|Sync|
|Serviço de Lançamentos|Modulo de Usuário|Validar Perfil do Usuário|In-process (Method Call)|Sync|
|Modulo de Usuário|PostgreSQL|Consultar Usuario|PostgreSQL Protocol|Sync|
|Serviço de Lançamentos|PostgreSQL|Persistir Lançamento|PostgreSQL Protocol|Sync|
|---|---|---|---|---|
|Frontend|Serviço de Lançamentos|Listar Lançamentos do dia|HTTP/REST|Sync|
|Serviço de Lançamentos|PostgreSQL|Consultar Lançamentos|PostgreSQL Protocol|Sync|
|---|---|---|---|---|
|Internal Scheduler|Serviço Consolidado|Consolidação de saldo diária automática|In-process (Scheduled Trigger)|Sync|
|Serviço Consolidado|Serviço de Lançamentos|Listar Lançamentos do dia|HTTP/REST|Sync|
|Serviço Consolidado|PostgreSQL|Persistir saldo consolidado|PostgreSQL Protocol|Sync|
|---|---|---|---|---|
|Internal Scheduler|Serviço Consolidado|Validar Consolidações diária em aberto|In-process (Startup Trigger)|Sync|
|Serviço Consolidado|Serviço de Lançamentos|Listar Lançamentos do dia|HTTP/REST|Sync|
|Serviço Consolidado|PostgreSQL|Persistir saldo consolidado|PostgreSQL Protocol|Sync|
|---|---|---|---|---|
|Frontend|Serviço Consolidado|Relatório Consolidado D-1|HTTP/REST|Sync|
|Serviço Consolidado|Modulo de Usuário|Validar Perfil do Usuário|HTTP/REST|Sync|
|Modulo de Usuário|PostgreSQL|Consultar Usuario|PostgreSQL Protocol|Sync|
|Serviço Consolidado|PostgreSQL|Consultar saldo consolidado|PostgreSQL Protocol|Sync|
|---|---|---|---|---|
|Frontend|Serviço Consolidado|Relatório saldo parcial atual|HTTP/REST|Sync|
|Serviço Consolidado|Modulo de Usuário|Validar Perfil do Usuário|HTTP/REST|Sync|
|Modulo de Usuário|PostgreSQL|Consultar Usuario|PostgreSQL Protocol|Sync|
|Serviço Consolidado|PostgreSQL|Consultar saldo consolidado|PostgreSQL Protocol|Sync|
|Serviço Consolidado|Serviço de Lançamentos|Listar Lançamentos do dia|HTTP/REST|Sync|
|Serviço de Lançamentos|PostgreSQL|Consultar Lançamentos|PostgreSQL Protocol|Sync|
|---|---|---|---|---|
|Frontend|Serviço Consolidado|Relatório Consolidado Periodo|HTTP/REST|Sync|
|Serviço Consolidado|Modulo de Usuário|Validar Perfil do Usuário|HTTP/REST|Sync|
|Modulo de Usuário|PostgreSQL|Consultar Usuario|PostgreSQL Protocol|Sync|
|Serviço Consolidado|PostgreSQL|Consultar saldo consolidado|PostgreSQL Protocol|Sync|
|---|---|---|---|---|
|Frontend|Modulo de Usuário|CRUD de Usuário|HTTP/REST|Sync|
|Serviço Consolidado|Modulo de Usuário|Validar Perfil do Usuário|HTTP/REST|Sync|
|Modulo de Usuário|PostgreSQL|Consultar Usuario|PostgreSQL Protocol|Sync|
|Modulo de Usuário|PostgreSQL|CRUD de Usuário|PostgreSQL Protocol|Sync|
|---|---|---|---|---|
|Frontend|Modulo de Usuário|Login/Logout|HTTP/REST|Sync|
|Modulo de Usuário|PostgreSQL|Consultar Usuario|PostgreSQL Protocol|Sync|
|---|---|---|---|---|

### Consolidation and Failure Recovery

A fonte da verdade para as movimentações financeiras está na tabela de lançamentos no banco de dados até o momento em que o saldo consolidado for calculado. Não deve ser possível inserir novos lançamentos após o encerramento de um dia, indepedentemente do cálculo do saldo. Registros de lançamentos são imutáveis. O usuário de acesso ao banco de dados do Serviço de Lançamentos não deve ter permissão para editar ou apagar registros da tabela de lançamento.

Seguindo a AP-003, inicialmente o Serviço Consolidado vai obter os lançamentos através de uma requisição HTTP/REST para o Serviço de Lançamentos. Caso esta abordagem provoque prejuízos ao Serviço de Lançamentos como na NFR-001, mas não limitado a, esta decisão pode ser revista para uma solução mais elaborada.

Novos lançamentos estão sujeitos a restrições das suas próprias regras de negócio, como por exemplo, a impossibilidade de lançamentos retroativos. Não existe qualquer dependência da criação de um novo lançamento para o cálculo do saldo consolidado.

Considerando eventuais atrasos no salvamento de lançamentos e que esta é uma operação síncrona, o evento de Consolidação de saldo disparado às 0h deverá respeitar um delay de três vezes o timeout desta requisição. Se o timeout for de 300 segundos, o delay respeitado deve ser de 900 segundos.

No caso de dias sem processamento após uma falha do consolidado, ao iniciar, o Serviço Consolidado validará se há dias em aberto. Encontrada a lacuna o fechamento deve iniciar imediatamente, de forma sequencial, do dia mais antigo para o mais recente. Se mais de uma instância realizar o fechamento de um dia paralelamente, ou se equivocadamente um dia já fechado for processado novamente, o uso da restrição ``UNIQUE`` sobre a data financeira e ``INSERT ... ON CONFLICT DO NOTHING`` durante a persistência no banco de dados garante que não hajam duplicações ou inconsistências.

Ao final da consolidação de um dia, o Serviço Consolidado deve conferir o resultado persistido. Caso o salvamento não tenha acontecido, um log de erro com a falha da consolidação deve ser gerado e a operação retentada por mais duas vezes. Se todas as 3 tentativas falharem, um outro log de erro informando que não foi possível o cálculo do consolidado deve ser criado. Se um saldo consolidado criado estiver divergente no momento da validação, um log de erro de divergência de valores deve ser criado e novos fechamentos não devem ser permitidos enquanto o problema não for solucionado.

Desta forma o Serviço Consolidado valida as informações e procura por evetuais inconsistências em dois momentos distintos: ao iniciar o serviço e ao final do processamento de cada dia.  

O saldo consolidado e calculado no momento do seu fechamento e persistido para futuras consultas. Ele possui o saldo anterior, o saldo atual, a soma de todos os créditos e a soma de todos os débitos.


## 4. API Design and Management

| Requirement | Method | Endpoint | Responsibility | Success | Errors |
|---|---|---|---|---|---|
|FR-001, FR-002|POST|/api/v1/financial-entry|Criar um lançamento|201|400, 401, 403|
|FR-001, FR-002|GET|/api/v1/financial-entry/{id}|Recuperar um Lançamento|200|400, 401, 403, 404|
|FR-005|GET|/api/v1/financial-entries|Recuperar Lançamentos de hoje|200, 204|400, 401, 403|
|FR-004|GET|/api/v1/financial-entries/{date}|Recuperar Lançamentos de um dia|200, 204|400, 401, 403|
|FR-004|GET|/api/v1/financial-balance/report/d1|Saldo consolidado D-1|200|400, 401, 403, 404|
|FR-005|GET|/api/v1/financial-balance/report/preliminary---|Saldo preliminar do dia atual|200, 204|400, 401, 403|
|FR-004|GET|/api/v1/financial-balance/report/period|Saldo consolidado por período|200, 204|400, 401, 403|
|FR-007|POST|/api/v1/user|Criar/Atualizar Usuário|201|400, 401, 403|
|FR-007|GET|/api/v1/user/{id}|Recuperar um Usuário|200|400, 401, 403, 404|
|FR-007|DELETE|/api/v1/user/{id}|Remover um Usuário|200|400, 401, 403|
|FR-004, FR-005, FR-007|GET|/api/v1/user/profile/{id}|Verificar Perfil do Usuário|200|400, 401, 404|
|FR-008|POST|/api/v1/user/login|Login um Usuário|200|400|
|FR-008|POST|/api/v1/user/logout/{id}|Logout um Usuário|200|400, 401|

### API Policies

- **Versioning:** Versionamento através da URI (/api/v1).
- **Authentication:** Autenticação baseada em JWT.
- **Data Format:** JSON com encoding UTF-8.
- **Error Handling:** Padronização conforme RFC 9457.
- **Documentation:** OpenAPI 3 e Swagger UI.
- **Security:** Comunicação através de HTTPS em produção.
- **Timeout:** 300 segundos.
- **Idempotency:** Utilização de `Idempotency-Key` em operações de escrita.
- **Documentation:** OpenAPI 3 e Swagger UI.
- **Security:** HTTPS em produção.
- **Observability:** Correlation ID, métricas de latência e taxa de erros.

## 5. Technology Architecture

| Category | Technology | Justification |
|----------|------------|---------------|
| Programming Language | Java 21 (LTS) | Maturidade, produtividade e domínio técnico. |
| Application Framework | Spring Boot | Agilidade no desenvolvimento de aplicações e serviços independentes. |
| Build and Dependency Management | Maven Wrapper | Gerenciamento de dependências e builds reproduzíveis. |
| Persistence | PostgreSQL | Integridade transacional, consistência e suporte a operações financeiras. |
| Data Access | Spring Data JPA / Hibernate | Simplificação da persistência e do desenvolvimento. |
| Database Migration | Flyway | Versionamento e evolução controlada do banco de dados. |
| Service Communication | HTTP/REST + JSON | Simplicidade, interoperabilidade e baixo acoplamento tecnológico. |
| Internal Communication | Java Method Invocation | Comunicação direta entre componentes do mesmo processo. |
| Task Scheduling | Spring Scheduling | Agendamento da consolidação diária sem infraestrutura adicional. |
| Authentication and Security | Spring Security + JWT | Autenticação e controle de acesso às APIs. |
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
|API de lançamentos e usuários|JVM|Container Docker|
|API de saldo consolidado|JVM|Container Docker|
|Frontend|Angular|Container Docker|
|Persistência|PostgreSQL|Container Docker com volume persistente|

Ambos os Containers Docker devem estar aptos a operações de *scalling up* e *scalling down* de forma independente. Segundo minha experiência profissional, aplicações que rodam sobre a JVM costumam ser mais sucetívies a alto consumo de memória do que alto consumo de cpu. Por este motivo, será utilizado inicialmente os valores de 20% e 80% como gatilhos para as operações de scalling. Mantendo no mínimo uma instância ativa da API de saldo consolidado e duas instâncias ativas da API de lançamentos e usuários, dada sua criticidade. Esta política pode ser revisada a qualquer momento, conforme necessidade justificada por dados de observabilidade.

O Frontend está em um Container Docker à parte por utilizar uma stack tecnológica diferente dos demais.

Neste primeiro momento, o deployment contará com apenas 1 instância do SGBD PostgreSQL, abrigando dois bancos diferentes, um para cada serviço. Em caso de necessidade justificada por dados de observabilidade, a estratégia pode ser atualizada para uma estrutura mais robusta, como por exemplo, um cluster ou instâncias do SGBD dedicadas a cada serviço.

### Operational Strategy

#### Security

- Autenticação baseada em JWT e controle de acesso através do Spring Security.
- Armazenamento de senhas utilizando hash seguro com BCrypt.
- Utilização de credenciais de banco de dados específicas para cada serviço, seguindo o princípio do menor privilégio.
- Restrição das permissões de atualização e exclusão dos registros de lançamentos financeiros.
- Configuração de credenciais e informações sensíveis através de variáveis de ambiente ou mecanismos de gerenciamento de segredos.
- Utilização de HTTPS em ambientes de produção.
- Prevenção da exposição de informações financeiras sensíveis, senhas e tokens nos logs.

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
| ADR-003 | Utilizar bancos de dados independentes por serviço. | Banco de dados compartilhado. | Preservar a propriedade dos dados, reduzir o acoplamento e favorecer o isolamento de falhas. | Maior quantidade de recursos de infraestrutura e necessidade de integração entre serviços. | NFR-001, NFR-004, AP-001, AP-005 |
| ADR-004 | Utilizar PostgreSQL como tecnologia de persistência. | Outros bancos relacionais ou bancos NoSQL. | Suporte a transações, precisão decimal, restrições de integridade, maturidade e ausência de custos de licenciamento do software. | Acoplamento aos recursos e características da tecnologia selecionada. | NFR-004, AP-002, AP-003, AP-005 |
| ADR-005 | Utilizar comunicação HTTP/REST entre os serviços. | Mensageria e comunicação orientada a eventos. | Reduzir a complexidade de integração e evitar infraestrutura adicional. A direção da dependência permite preservar a disponibilidade dos lançamentos. | Dependência temporal do consolidado em relação ao serviço de lançamentos e necessidade de mecanismos de recuperação. | NFR-001, BR-005, AP-003 |
| ADR-006 | Calcular e persistir previamente os saldos consolidados. | Calcular o saldo a cada requisição de consulta. | Reduzir processamento redundante, movimentação de dados e latência das consultas. | Necessidade de processamento periódico e mecanismos de recuperação. | NFR-002, NFR-003, BR-003, AP-002 |
| ADR-007 | Manter os registros de lançamentos imutáveis. | Permitir alterações e exclusões de lançamentos. | Preservar a integridade e a rastreabilidade das movimentações financeiras. | Correções de lançamentos exigirão mecanismos compensatórios ou evolução das regras de negócio. | BR-004, NFR-004, AP-005 |
| ADR-008 | Utilizar agendamento interno para processamento da consolidação. | Agendador externo ou mensageria. | Atender à periodicidade exigida sem introduzir novos componentes de infraestrutura. | Necessidade de controlar concorrência, idempotência e recuperação de execuções pendentes. | BR-005, BR-009, BR-012, AP-003 |
| ADR-009 | Processar consolidações pendentes em ordem cronológica. | Processamento paralelo e independente dos dias pendentes. | Preservar a dependência entre o saldo anterior e o saldo do dia processado. | Maior tempo de recuperação quando houver muitos dias pendentes. | BR-003, BR-005, NFR-004, AP-005 |
| ADR-010 | Utilizar Java 21 e Spring Boot. | Outros ecossistemas de desenvolvimento backend. | Aproveitar a experiência técnica existente, a maturidade do ecossistema e os recursos disponíveis para desenvolvimento, segurança, persistência e observabilidade. | Dependência do ecossistema Java e consumo de recursos da JVM. | AP-003 |
| ADR-011 | Utilizar Docker Compose para execução local. | Kubernetes ou provisionamento manual. | Simplificar a reprodução do ambiente pelo avaliador e reduzir a complexidade operacional. | Ausência de mecanismos nativos avançados de orquestração e escalabilidade automática. | AP-003 |
| ADR-012 | Realizar autenticação baseada em JWT. | Sessões mantidas no servidor. | Favorecer a autenticação em serviços distribuídos e reduzir a necessidade de compartilhamento de estado de sessão. | Necessidade de gerenciamento de chaves, expiração e estratégia de revogação de tokens. | FR-008, AP-001, AP-005 |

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