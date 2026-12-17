# Bootstrap e revisão de implementação

O backend contém duas aplicações Spring Boot independentes. Angular fica em `frontend/`. PostgreSQL mantém bancos `entries` e `consolidation`, com papéis próprios e migrações Flyway por serviço. [Quick Start](../../README.md#quick-start), [testes](../../README.md#tests).

## Validation record

- O Maven Wrapper empacotou os dois backends com Java 21. O build Angular passou com Node.js 24 e as dependências travadas.
- O Compose passou na validação com perfil de testes. Em projeto novo, foram geradas três imagens, verificados os dois health checks, o shell do Angular, a segregação dos papéis de banco e o k6 2.4.0.
- Os containers, rede e volume temporários foram removidos. O CI hospedado ficou fora daquela verificação.

## Implementation review

- No M8.6, passaram 15 testes unitários Java, 19 de integração PostgreSQL e cinco unitários do frontend. Os testes cobriram contratos de entrada e relatório, conflito de dia aberto, erro D-1 e resposta por período sem corpo.
- O Quick Start usou Compose descartável. A data semeada consolidou R$ 100,25. O smoke verificou créditos, débitos, idempotência, permissões e cobertura do período. Repetir o provisionamento preservou as contas e as movimentações históricas.
- Repetir o setup preservou os arquivos. Com volume prévio e sem arquivo de ambiente, o setup recusou novas credenciais. Arquivos de ambiente e chaves privadas ficaram com acesso restrito ao proprietário. A revisão verificou links e segredos, sem ensaio de carga.
