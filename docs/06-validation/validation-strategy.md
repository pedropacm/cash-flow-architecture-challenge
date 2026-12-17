# Validation Strategy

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
