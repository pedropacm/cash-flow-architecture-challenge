# Technology Architecture

| Category | Technology | Justification |
|----------|------------|---------------|
| Programming Language | Java 21 (LTS) | Maturidade, produtividade e domínio técnico. |
| Application Framework | Spring Boot | Agilidade no desenvolvimento de aplicações e serviços independentes. |
| Build and Dependency Management | Maven Wrapper | Gerenciamento de dependências e builds reproduzíveis. |
| Persistence | PostgreSQL | Integridade transacional, consistência e suporte a operações financeiras. |
| Data Access | Spring Data JPA / Hibernate e Spring JDBC | JPA com Hibernate no repositório de contas. JdbcClient para lançamentos, calendário e saldos, com SQL explícito para locks e idempotência. |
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

## Escalabilidade e cache

Pré-computação (ADR-006) e imutabilidade (ADR-007) permitem atender D-1 e período por leitura do banco do Consolidado. A consulta dispensa chamada remota a Lançamentos. A execução local de M9 e M12 mediu apenas D-1 aquecido, sem escrita concorrente sustentada. Ela sustenta o cenário local e a opção atual por manter o banco como única fonte da consulta. [M9](../06-validation/quality-and-performance.md), [M12](../09-final-assessment/architecture-assessment.md#post-remediation-outage-and-load).

Em produção, medir por serviço e rota. Como gatilho inicial proposto, ampliar horizontalmente quando CPU ou heap útil ultrapassarem 80% por 15 min junto de aumento de latência, com folga no pool de conexões. Considerar redução após uso sustentado abaixo de 20%, preservando duas réplicas. Considerar mais memória por réplica se o perfil indicar pressão de GC contínua. Dimensionar o PostgreSQL separadamente se o gargalo for CPU, IOPS, memória ou pool. Usar planos SQL, espera de locks por data, tempo de fechamento e filas de conexão para distinguir essas causas. Réplicas de aplicação também multiplicam conexões e podem piorar a contenção. O fechamento espera escritas admitidas para a mesma data e a recuperação processa dias em sequência.

Reavaliar cache se em ensaio de tráfego representativo o banco superar 70% de CPU ou I/O por 15 min, perfis apontarem repetição de consultas e o p95 interno de D-1 exceder 1 s, ou a perda ultrapassar 5%, após revisão de índices e pool. Esses limiares são propostas de diagnóstico. Se houver ganho demonstrável, começar por D-1 por data e respeitar autorização, fuso e publicação tardia. Períodos incompletos e respostas sem saldo exigem expiração ou invalidação quando novos dias forem consolidados. Manter o banco como autoridade e validar o comportamento com cache indisponível.
