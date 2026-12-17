# Glossário

| Termo | Uso na solução |
|---|---|
| Movimentação financeira / Lançamento (Financial Entry) | Registro imutável de uma entrada ou saída, identificado por usuário, data financeira, data de criação, valor, natureza e descrição. A natureza externa é `CREDITO` ou `DEBITO`. |
| Dia financeiro (Financial Day) | Período correspondente a uma data no fuso horário financeiro configurado. Possui estado aberto (`OPEN`) ou encerrado (`CLOSED`). |
| Calendário financeiro | Configuração compartilhada de data inicial e fuso horário que define os dias financeiros considerados por ambos os serviços. A configuração é persistida e permanece estável. |
| Fechamento financeiro (Financial Day Closure) | Operação que encerra um dia após seu término e após a conclusão dos lançamentos já admitidos. A partir do encerramento, não são aceitos novos lançamentos para aquela data. |
| Consolidação diária (Daily Consolidation) | Processo que calcula e persiste o saldo de um dia encerrado, considerando o saldo anterior e os créditos e débitos do dia. |
| Saldo anterior / Saldo consolidado (Daily Balance) | O saldo anterior corresponde ao consolidado do dia precedente (zero no início). O saldo do dia encerrado resulta da soma do saldo anterior, dos créditos e dos débitos com sinal negativo. |
| Dia pendente de consolidação | Dia financeiro encerrável que ainda não possui consolidação verificada. É recuperado em ordem cronológica pelo agendador. |
| Funcionário, Contador e Gestor | Perfis de negócio utilizados no RBAC. Funcionário registra lançamentos; Contador registra e consulta relatórios; Gestor consulta relatórios. |
| Architecture Concern (CON) | Preocupação de um stakeholder com a arquitetura, como disponibilidade dos lançamentos e confiabilidade dos relatórios. |
| Architecture Principle (AP) | Diretriz duradoura que orienta decisões. O projeto estabelece princípios de decomposição, eficiência, simplicidade, alinhamento organizacional e integridade. |
| Architecture Decision Record (ADR) | Registro de uma decisão arquitetural, incluindo alternativas, justificativa, consequências e critérios de validação ou revisão. |
| Architecture Building Block (ABB) | Capacidade arquitetural abstrata, independente de uma implementação específica, como controle de acesso ou persistência. |
| Solution Building Block (SBB) | Realização concreta de um ou mais ABBs, como o serviço de lançamentos ou o perfil de observabilidade. |
| Pessimistic Locking / Row-level Lock | Bloqueio pessimista adquire um lock antes de uma operação sensível. Os locks são aplicados ao registro de cada dia financeiro (row-level), e não à tabela inteira. |
| Shared Lock / Exclusive Lock | Lançamentos obtêm locks compartilhados com `FOR SHARE`, permitindo operações compatíveis simultâneas; o fechamento utiliza `FOR UPDATE`, aguardando os locks conflitantes antes de encerrar o dia. |
| Lock Contention / Lock Timeout | Contenção é a espera por um lock incompatível. O timeout limita essa espera (um segundo na configuração de lançamentos), possibilitando resposta controlada e retentativa. |
| Idempotência / Idempotency-Key / Replay | Repetir uma operação lógica não produz efeitos financeiros adicionais. A chave de idempotência identifica o lançamento; reexecutar com a mesma chave e conteúdo retorna o registro original, e conteúdo divergente gera conflito. |
| Divergência de consolidação | Inconsistência entre um resultado calculado e um resultado já persistido. É registrada e bloqueia o processamento subsequente até investigação. |
| JWT — JSON Web Token / Claims / Bearer | Token assinado que transporta declarações de identidade e permissões. É enviado como Bearer; os serviços validam assinatura, emissor (issuer), destinatário (audience) e expiração. Seu conteúdo não é criptografado pelo mecanismo de assinatura. |
| RBAC — Role-Based Access Control | Modelo de autorização baseado em perfis. Controla as operações permitidas a funcionários, contadores e gestores. |
| M2M — Machine-to-Machine / Scope | Comunicação autenticada entre serviços com identidade própria. O scope delimita permissões do Consolidado, como fechar dias e ler movimentações encerradas. |
| VerifyJWT / Quota / SpikeArrest | Políticas Apigee consideradas para evolução corporativa: verificação de JWT, limitação de consumo por consumidor e proteção contra picos, respectivamente. Não foram implementadas. |
| Request Loss / Taxa de perda | Proporção de requisições programadas que não recebem sucesso válido no prazo, incluindo falhas HTTP, de comunicação, conteúdo inválido, timeouts e iterações descartadas. O limite do desafio é de 5%. |
| Lockfile (`package-lock.json`) | Registro das versões resolvidas das dependências npm, utilizado para instalações reproduzíveis e análise de vulnerabilidades. |
| Observabilidade / Correlation ID / SLF4J / Logback | Compreensão do estado do sistema por sinais operacionais. IDs de correlação permitem associar requisições e eventos; SLF4J e Logback registram os logs. |
| Gate estrito / Gate demonstrativo | O modo estrito bloqueia achados High/Critical. O modo demonstrativo reconhece apenas exceções exatas, temporárias e aprovadas pelo ADR-015, mantendo bloqueios para novos achados, expiração ou inventário inválido. |
| RPO / RTO | Metas de perda tolerável de dados e tempo para restaurar o serviço, respectivamente. |
| PITR | Restauração a um ponto no tempo mediante backup e logs de transação. |
| Perda no cenário de carga | Requisição programada sem resposta válida no prazo, incluindo ausência de execução. |
| Lease do scheduler | Direito de executar adquirido por tempo limitado e renovável. É uma proposta de coordenação entre réplicas. |

[Requisitos e identificadores](02-requirements/requirements.md), [decisões de arquitetura](08-architecture-governance/decisions/README.md).
