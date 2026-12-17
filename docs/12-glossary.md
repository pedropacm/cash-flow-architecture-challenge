# 12 — Glossary

Este glossário reúne termos, siglas e conceitos utilizados na documentação, nas decisões arquiteturais, na implementação e na validação do desafio de gestão de fluxo de caixa. As definições são contextualizadas à solução e não constituem um catálogo geral de engenharia de software.

Quando um conceito corresponde a uma alternativa avaliada, a um requisito opcional ou a uma evolução prevista, essa condição é indicada para não confundi-lo com uma funcionalidade entregue.

## 1. Business and Financial Domain

| Termo | Definição no contexto da solução |
|---|---|
| Fluxo de caixa (Cash Flow) | Controle das entradas e saídas de recursos financeiros ao longo do tempo, permitindo acompanhar a evolução do saldo da empresa. |
| Movimentação financeira / Lançamento (Financial Entry) | Registro imutável de uma entrada ou saída, identificado por usuário, data financeira, data de criação, valor, natureza e descrição. A natureza externa é `CREDITO` ou `DEBITO`. |
| Crédito (Credit) / Débito (Debit) | Crédito é uma entrada que aumenta o saldo e deve ter valor positivo; débito é uma saída que reduz o saldo e deve ter valor negativo. |
| Dia financeiro (Financial Day) | Período correspondente a uma data no fuso horário financeiro configurado. Possui estado aberto (`OPEN`) ou encerrado (`CLOSED`). |
| Data financeira / Data de criação | A primeira identifica a data à qual o lançamento pertence, igual ou posterior ao dia vigente para novos registros; a segunda é o instante de registro definido pelo backend. |
| Calendário financeiro | Configuração compartilhada de data inicial e fuso horário que define os dias financeiros considerados por ambos os serviços. A configuração é persistida e permanece estável. |
| Fechamento financeiro (Financial Day Closure) | Operação que encerra um dia após seu término e após a conclusão dos lançamentos já admitidos. A partir do encerramento, não são aceitos novos lançamentos para aquela data. |
| Consolidação diária (Daily Consolidation) | Processo que calcula e persiste o saldo de um dia encerrado, considerando o saldo anterior e os créditos e débitos do dia. |
| Saldo anterior / Saldo consolidado (Daily Balance) | O saldo anterior corresponde ao consolidado do dia precedente (zero no início). O saldo do dia encerrado resulta da soma do saldo anterior, dos créditos e dos débitos com sinal negativo. |
| D-1 | Dia financeiro imediatamente anterior ao dia vigente. O relatório D-1 consulta o saldo consolidado dessa data. |
| Relatório por período | Consulta dos saldos verificados e persistidos entre duas datas financeiras, inclusive. Dias não consolidados são sinalizados na interface. |
| Saldo preliminar | Saldo estimado de um dia ainda aberto, sujeito a novas movimentações. É requisito opcional não implementado. |
| Auditoria financeira | Conferência das movimentações e dos resultados financeiros. O relatório detalhado de auditoria é opcional e não foi implementado; a solução preserva os registros para rastreabilidade. |
| Dia pendente de consolidação | Dia financeiro encerrável que ainda não possui consolidação verificada. É recuperado em ordem cronológica pelo agendador. |
| Funcionário, Contador e Gestor | Perfis de negócio utilizados no RBAC. Funcionário registra lançamentos; Contador registra e consulta relatórios; Gestor consulta relatórios. |
| CRUD — Create, Read, Update, Delete | Operações de criação, consulta, atualização e exclusão. O CRUD de usuários foi previsto como opcional e não foi implementado; os lançamentos são imutáveis. |

## 2. Requirements and Architecture Governance

| Termo ou sigla | Definição no contexto da solução |
|---|---|
| Stakeholder (STK) | Parte interessada na solução, como comerciante, equipe de contabilidade ou funcionários, cujas necessidades influenciam decisões arquiteturais. |
| Architecture Concern (CON) | Preocupação de um stakeholder com a arquitetura, como disponibilidade dos lançamentos e confiabilidade dos relatórios. |
| Business Goal (BG) | Objetivo de negócio que orienta a solução, como aprimorar o controle financeiro e acompanhar a evolução do saldo. |
| Business Capability (BC) | Capacidade de negócio necessária para gerar valor, como gestão de lançamentos, consolidação diária e relatórios financeiros. |
| Functional Requirement (FR) | Requisito funcional que descreve o comportamento esperado do sistema, como registrar créditos e débitos ou consultar um saldo. |
| Non-Functional Requirement (NFR) | Requisito não funcional que estabelece uma característica de qualidade ou condição de funcionamento, como isolamento, desempenho ou integridade. |
| Business Rule (BR) | Regra de negócio que especifica condições, restrições ou cálculos, como a impossibilidade de alterar lançamentos e a fórmula do saldo. |
| Assumption (ASM) | Premissa adotada para avançar com o projeto na ausência de informação definitiva, como a necessidade de autenticação local. |
| Constraint (Restrição) | Limite técnico, organizacional ou de entrega que condiciona as alternativas disponíveis. |
| Must / Could | Prioridades utilizadas na matriz de requisitos: Must identifica o compromisso obrigatório da entrega; Could indica funcionalidade desejável, mas dispensável no recorte. |
| Acceptance Criteria | Condições verificáveis que permitem determinar se um requisito foi atendido. |
| Deliverable (DEL) | Entregável comprometido com o desafio, como arquitetura documentada, aplicação, testes, ambiente e documentação de operação. |
| Architecture Vision / Architecture Scope | Visão que sintetiza problema, valor e objetivos; escopo delimita os domínios, responsabilidades e perspectivas tratados pelo projeto. |
| Domain of Architecture | Perspectiva de análise arquitetural: negócios (capacidades), dados (informações), aplicações (responsabilidades e interações) e tecnologia (infraestrutura e execução). |
| Architecture Principle (AP) | Diretriz duradoura que orienta decisões. O projeto estabelece princípios de decomposição, eficiência, simplicidade, alinhamento organizacional e integridade. |
| Architecture Decision Record (ADR) | Registro de uma decisão arquitetural, incluindo alternativas, justificativa, consequências e critérios de validação ou revisão. |
| Architecture Driver | Objetivo, requisito, restrição ou princípio que motiva uma decisão arquitetural. |
| Architecture Standard / Reference Architecture | Padrão estabelece uma convenção reutilizável (por exemplo, versionamento de API); arquitetura de referência reúne decisões e estruturas que orientam novas soluções, sujeita à avaliação do contexto. |
| Architecture Building Block (ABB) | Capacidade arquitetural abstrata, independente de uma implementação específica, como controle de acesso ou persistência. |
| Solution Building Block (SBB) | Realização concreta de um ou mais ABBs, como o serviço de lançamentos ou o perfil de observabilidade. |
| Architecture Repository / Architecture as Code | Repositório versionado de princípios, decisões, padrões, blocos e referências. A prática Architecture as Code mantém esses artefatos em arquivos que evoluem junto com o código. |
| Architecture Governance | Processo de propor, revisar, aprovar, acompanhar e evoluir decisões e artefatos, preservando conformidade e conhecimento. |
| Architecture Baseline | Conjunto de artefatos, requisitos e decisões vigentes utilizados como referência para avaliar mudanças na solução. |
| Artifact Lifecycle | Ciclo de vida de um artefato: Draft (elaboração), Proposed (proposta), Reviewed (revisão), Accepted (vigente) e Deprecated/Superseded (descontinuado ou substituído). |
| Traceability Matrix (Matriz de rastreabilidade) | Relaciona requisitos, decisões, implementação e evidências de teste, permitindo verificar o atendimento aos compromissos arquiteturais. |
| Trade-off | Compromisso entre características concorrentes de uma alternativa, como maior isolamento versus complexidade operacional. |
| Technical Debt (Débito técnico) | Limitação ou compromisso técnico que requer tratamento futuro, registrado com contexto e consequências. |
| Risk Acceptance (Aceitação de risco) | Decisão formal de tolerar um risco delimitado, com responsável, justificativa, controles e prazo. O ADR-015 restringe a aceitação à demonstração local. |
| TOGAF — The Open Group Architecture Framework | Framework de arquitetura corporativa utilizado como referência adaptada para princípios, domínios, decisões, governança e reutilização, sem aplicar todo o seu processo formal. |
| arc42 | Template de documentação de arquitetura de software. O projeto utiliza uma estrutura simplificada, reunindo visões, estratégia, decisões e requisitos de qualidade. |
| C4 Model | Modelo de visualização arquitetural baseado em níveis de contexto, contêineres, componentes e código. A solução documenta as visões de contexto e contêineres. |

## 3. Application Architecture and Integration

| Termo | Definição no contexto da solução |
|---|---|
| Domínio funcional | Fronteira lógica que reúne responsabilidades relacionadas ao negócio. Lançamentos, Consolidado e Usuários são os domínios identificados. |
| Módulo | Agrupamento lógico de funcionalidades dentro de uma aplicação. O módulo de usuários integra o serviço de lançamentos, sem deployment próprio. |
| Componente | Parte identificável da solução que possui responsabilidades específicas e interage por meio de interfaces. Não implica necessariamente execução independente. |
| Architectural Unit (AU) | Unidade arquitetural identificada por responsabilidade e estratégia de implantação. O projeto define quatro AUs, incluindo o módulo integrado de usuários. |
| Unidade de deployment | Elemento implantável de maneira independente. Os serviços de lançamentos e consolidação e o frontend são unidades distintas; o módulo de usuários não é. |
| Coesão / Acoplamento / Granularidade | Coesão expressa afinidade das responsabilidades; acoplamento, grau de dependência entre elementos; granularidade, nível de divisão arquitetural. São avaliados em conjunto no AP-001. |
| Serviços independentes | Estilo adotado, no qual lançamentos e consolidação executam separadamente, possuem dados próprios e se comunicam por contratos explícitos. |
| Monolito modular | Aplicação implantada como uma unidade, organizada internamente em módulos. Foi avaliado como alternativa, mas não adotado como estilo predominante. |
| EDA — Event-Driven Architecture | Arquitetura orientada a eventos, na qual produtores publicam eventos para processamento desacoplado. Foi avaliada como alternativa, mas não adotada como estilo predominante. |
| SOA — Service-Oriented Architecture | Estilo orientado a serviços reutilizáveis e contratos de integração. Foi avaliado e descartado como abordagem predominante neste recorte. |
| Mensageria | Comunicação por mensagens, potencialmente assíncrona, entre produtores e consumidores. Avaliada como alternativa à comunicação REST, sem implantação de broker no projeto. |
| Comunicação síncrona / Assíncrona / Dependência temporal | Em chamadas síncronas o chamador aguarda resposta e depende da disponibilidade simultânea do destino; na comunicação assíncrona o processamento pode ocorrer posteriormente. A integração HTTP adotada é síncrona. |
| In-process | Comunicação por invocação direta de métodos ou componentes dentro do mesmo processo, sem chamada de rede. É utilizada pelo agendador e pelos mecanismos internos dos serviços. |
| Scheduler / Startup Trigger / Periodic Trigger | Agendador interno do Consolidado que dispara processamento à meia-noite financeira, na inicialização (startup trigger) e em verificações periódicas (periodic trigger). |
| Frontend / Backend | O frontend Angular oferece interação com o usuário; os backends Java implementam regras, autorização, persistência e APIs dos serviços. |
| DI — Dependency Injection / IoC — Inversion of Control | Injeção de dependências e inversão de controle: os componentes recebem suas dependências por meio do framework, em vez de criá-las diretamente. Spring utiliza esse mecanismo para estruturar serviços, repositórios e testes. |
| MVC — Model–View–Controller | Padrão de separação de responsabilidades entre modelo, apresentação e controle. O Spring Web MVC é utilizado no backend para tratamento de requisições REST; a interface web é implementada separadamente em Angular. |
| Reverse Proxy (Proxy reverso) | Componente intermediário que atende o cliente e encaminha requisições aos serviços internos. O Nginx expõe somente as rotas públicas necessárias. |
| Same Origin (Mesma origem) | Estratégia na qual a interface e suas chamadas de API utilizam a mesma origem HTTP no navegador, por intermédio do Nginx. |
| API Gateway | Plataforma de entrada e gestão de APIs, capaz de aplicar políticas de segurança, tráfego e governança. É uma possibilidade corporativa; o proxy Nginx não equivale a uma plataforma completa de gestão de APIs. |
| Apigee | Plataforma corporativa de gestão de APIs mencionada como possibilidade de evolução para publicação de contratos, validação de tokens, quotas e controle de picos. Não foi implantada. |

## 4. Data Architecture and Integrity

| Termo | Definição no contexto da solução |
|---|---|
| Data Ownership / Source of Truth | Propriedade dos dados define o serviço responsável por uma informação. Lançamentos é a fonte autoritativa das movimentações; Consolidado é proprietário dos saldos verificados. |
| Banco de dados lógico | Banco com esquema, dados e credenciais próprios. A demonstração utiliza dois bancos lógicos separados dentro de uma mesma instância PostgreSQL. |
| Domínio de falha | Conjunto de recursos afetados por uma falha comum. A instância PostgreSQL compartilhada é um domínio de falha reconhecido na arquitetura demonstrativa. |
| Schema / Database Migration | Esquema define a estrutura de tabelas e restrições do banco; migrations são suas alterações versionadas e controladas pelo Flyway. |
| Persistência durável | Armazenamento de informações que não depende da memória do processo para sobreviver à sua reinicialização. |
| Imutabilidade | Propriedade dos registros financeiros que impede alterações ou exclusões após a criação, protegendo a integridade histórica. |
| Transação / Atomicidade / Commit / Rollback | Unidade de trabalho no banco: suas alterações são confirmadas em conjunto (commit) ou revertidas (rollback), preservando a atomicidade das operações financeiras. |
| Controle de concorrência | Mecanismos que coordenam operações simultâneas para preservar a consistência dos dados. |
| Pessimistic Locking / Row-level Lock | Bloqueio pessimista adquire um lock antes de uma operação sensível. Os locks são aplicados ao registro de cada dia financeiro (row-level), e não à tabela inteira. |
| Shared Lock / Exclusive Lock | Lançamentos obtêm locks compartilhados com `FOR SHARE`, permitindo operações compatíveis simultâneas; o fechamento utiliza `FOR UPDATE`, aguardando os locks conflitantes antes de encerrar o dia. |
| Lock Contention / Lock Timeout | Contenção é a espera por um lock incompatível. O timeout limita essa espera (um segundo na configuração de lançamentos), possibilitando resposta controlada e retentativa. |
| Connection Pool | Conjunto de conexões de banco reutilizáveis. Sua utilização deve ser avaliada juntamente com latência e contenção em cenários de concorrência. |
| UNIQUE Constraint / ON CONFLICT DO NOTHING | Restrições de unicidade impedem duplicações de saldo ou chave de idempotência. O PostgreSQL permite ignorar uma inserção conflitante e verificar o registro existente. |
| Idempotência / Idempotency-Key / Replay | Repetir uma operação lógica não produz efeitos financeiros adicionais. A chave de idempotência identifica o lançamento; reexecutar com a mesma chave e conteúdo retorna o registro original, e conteúdo divergente gera conflito. |
| Divergência de consolidação | Inconsistência entre um resultado calculado e um resultado já persistido. É registrada e bloqueia o processamento subsequente até investigação. |
| BigDecimal / NUMERIC / lossless-json | Mecanismos de preservação da precisão monetária no Java, no PostgreSQL e no frontend, respectivamente, evitando conversões para ponto flutuante binário. |
| Materialização / Precomputation | Cálculo antecipado e persistência de resultados destinados a consultas repetidas. O saldo é calculado no fechamento e consultado posteriormente sem recomputar os lançamentos. |
| Consistência eventual | Modelo em que informações relacionadas podem divergir temporariamente até a convergência. Foi considerada na avaliação de alternativas de integração; o fechamento da solução depende de garantias transacionais explícitas. |

## 5. API Design and Security

| Termo ou sigla | Definição no contexto da solução |
|---|---|
| API — Application Programming Interface | Interface que estabelece operações e contratos de comunicação entre aplicações. |
| HTTP — Hypertext Transfer Protocol | Protocolo empregado nas chamadas entre frontend, proxy e serviços backend. |
| REST — Representational State Transfer | Estilo arquitetural utilizado nas APIs HTTP, com recursos, URIs, métodos e respostas padronizados. |
| JSON — JavaScript Object Notation | Formato utilizado na representação dos dados trocados pelas APIs, com preservação da precisão dos valores monetários. |
| UTF-8 | Codificação de caracteres utilizada nas mensagens JSON, permitindo também textos e dados de negócio em português. |
| Endpoint / URI / Métodos HTTP | A URI identifica o recurso e o método HTTP define a operação, como GET (consulta), POST (criação ou operação específica), PUT (operação idempotente) e DELETE (exclusão, no CRUD opcional). |
| HTTP Status Code | Código que comunica o resultado de uma requisição. Exemplos no projeto: 200/201/204 (sucesso), 400 (dados inválidos), 401 (autenticação), 403 (permissão), 404 (não encontrado), 409 (conflito) e 503 (indisponibilidade temporária). |
| Versionamento de API | Evolução controlada do contrato, expressa pela versão na URI, como `/api/v1` e `/internal/v1`. |
| OpenAPI / Swagger UI / Springdoc | OpenAPI descreve o contrato HTTP; Swagger UI permite explorá-lo; Springdoc integra a geração e publicação desses recursos aos backends Spring. |
| RFC 9457 — Problem Details for HTTP APIs | Referência para padronização de informações de erro em APIs HTTP, permitindo tratamento consistente por clientes. |
| Autenticação / Autorização | Autenticação verifica a identidade; autorização verifica permissões para acessar operações e recursos. A última é aplicada localmente nos backends, não apenas na interface. |
| JWT — JSON Web Token / Claims / Bearer | Token assinado que transporta declarações de identidade e permissões. É enviado como Bearer; os serviços validam assinatura, emissor (issuer), destinatário (audience) e expiração. Seu conteúdo não é criptografado pelo mecanismo de assinatura. |
| RS256 | Algoritmo de assinatura assimétrica RSA com SHA-256 utilizado no JWT. O emissor possui a chave privada e os serviços validam com a chave pública. |
| RBAC — Role-Based Access Control | Modelo de autorização baseado em perfis. Controla as operações permitidas a funcionários, contadores e gestores. |
| M2M — Machine-to-Machine / Scope | Comunicação autenticada entre serviços com identidade própria. O scope delimita permissões do Consolidado, como fechar dias e ler movimentações encerradas. |
| HTTP Basic Authentication | Esquema de autenticação por credenciais utilizado para obtenção do token M2M e coleta autenticada de métricas. Em produção, exige proteção do transporte por HTTPS. |
| BCrypt | Algoritmo de hashing de senhas com salt e custo computacional configurável. As senhas de usuários e credenciais verificadas por esse mecanismo não são persistidas em texto claro. |
| Least Privilege (Menor privilégio) | Princípio de conceder apenas as permissões necessárias para cada usuário, serviço ou papel de banco. |
| HTTPS / TLS | Transporte HTTP protegido por criptografia TLS, previsto para produção. A demonstração utiliza HTTP em ambiente local. |
| Secret (Segredo) | Informação sensível, como senha ou chave privada, provisionada localmente e mantida fora do controle de versão. |
| API Policy | Regra aplicada ao acesso e comportamento de uma API, como autenticação, autorização, versionamento, timeout, restrição de rotas e observabilidade. |
| VerifyJWT / Quota / SpikeArrest | Políticas Apigee consideradas para evolução corporativa: verificação de JWT, limitação de consumo por consumidor e proteção contra picos, respectivamente. Não foram implementadas. |

## 6. Quality, Resilience and Performance

| Termo | Definição no contexto da solução |
|---|---|
| Quality Attribute (Atributo de qualidade) | Característica arquitetural mensurável, como disponibilidade, desempenho, integridade, resiliência ou manutenibilidade. |
| Disponibilidade / Isolamento de falhas / Resiliência | Disponibilidade mantém operações acessíveis; isolamento limita a propagação de falhas; resiliência preserva operações essenciais e permite recuperar pendências. A interrupção do Consolidado não impede novos lançamentos. |
| Integridade de dados | Garantia de que as informações permaneçam corretas, consistentes e protegidas contra modificações indevidas. |
| Timeout | Limite de espera de uma operação, como conexão HTTP ou requisição. Seu vencimento não prova que a operação no servidor foi cancelada. |
| Retry / Retry Delay | Repetição limitada de uma operação após falha transitória e intervalo entre tentativas. O Consolidado utiliza duas retentativas após 5 e 15 segundos, preservando dias pendentes quando esgotadas. |
| Throughput / Arrival Rate / VU / Dropped Iteration | Throughput mede operações bem-sucedidas por tempo; arrival rate é a taxa programada (50 req/s). VUs executam o cenário k6; uma dropped iteration não pôde iniciar e conta como perda. |
| Latência / p50, p95 e p99 | Latência é o tempo decorrido da operação. Percentis p50, p95 e p99 são valores abaixo dos quais se encontram aproximadamente 50%, 95% e 99% das observações. |
| Processing Budget | Orçamento de tempo destinado ao processamento interno. O projeto utiliza 1,5 segundo como referência para a consulta do consolidado, distinta do timeout de 2 segundos do cliente. |
| Request Loss / Taxa de perda | Proporção de requisições programadas que não recebem sucesso válido no prazo, incluindo falhas HTTP, de comunicação, conteúdo inválido, timeouts e iterações descartadas. O limite do desafio é de 5%. |
| Escalabilidade horizontal / vertical | Aumento da capacidade pela adição de réplicas ou pelo aumento de recursos de uma instância. A arquitetura prevê evolução independente dos serviços, não validada em produção. |
| Alta disponibilidade (HA) | Estratégia de redundância e recuperação para reduzir indisponibilidade diante de falhas. É uma evolução de produção; não foi demonstrada pela instância PostgreSQL única. |
| Garbage Collection (GC) | Mecanismo da JVM que recupera memória de objetos não mais utilizados, relevante para análise de desempenho e capacidade. |
| Backup / Restore / Disaster Recovery | Cópia, restauração e procedimentos de recuperação de dados e serviços após falhas. São evoluções de produção não validadas neste desafio. |

## 7. Testing and Validation

| Termo | Definição no contexto da solução |
|---|---|
| Teste unitário / Integração / Concorrência | O unitário valida componentes isolados; o de integração verifica dependências e contratos reais; o de concorrência verifica operações simultâneas, incluindo locks e idempotência. |
| Teste de carga / Resiliência | O teste de carga mede desempenho sob taxa controlada. O de resiliência provoca uma falha controlada e verifica continuidade e recuperação. |
| Smoke Test | Verificação rápida e integrada de que os componentes iniciam, se comunicam e executam os fluxos essenciais. |
| E2E — End-to-End | Validação de ponta a ponta de um fluxo de uso. O smoke integrado exercita APIs e entrega de assets via proxy; a navegação manual em navegador não foi validada no M12. |
| Mock | Substituto controlado de uma dependência, utilizado em testes para isolar o comportamento ou simular interações. |
| Fixture | Conjunto de dados ou estado preparado para reproduzir um cenário, como créditos e débitos históricos usados para demonstrar a consolidação. |
| JUnit 5 / Mockito | Ferramentas Java para estruturar testes automatizados e utilizar substitutos controlados de dependências. |
| Testcontainers | Biblioteca que permite executar dependências reais em contêineres descartáveis. É utilizada nos testes de integração com PostgreSQL. |
| k6 | Ferramenta de testes de carga utilizada para validar a taxa de chegada, o percentual de perdas e a distribuição de latências do consolidado. |
| Evidência de validação / Benchmark | Evidência registra resultado verificável de testes ou medições. Benchmark é um ensaio de desempenho sob condições documentadas, sem extrapolar automaticamente para produção. |

## 8. Technology Architecture and Delivery

| Termo ou tecnologia | Definição no contexto da solução |
|---|---|
| Java 21 LTS / JVM — Java Virtual Machine | Java 21 é a versão de suporte prolongado da linguagem e plataforma Java adotada; JVM é o ambiente de execução que gerencia bytecode e memória. |
| Spring Boot / Security / Scheduling | Spring Boot estrutura os backends, Spring Security implementa autenticação e autorização, e Spring Scheduling agenda consolidação e recuperação. |
| Spring Data JPA / Hibernate | Integração de persistência e implementação de mapeamento objeto-relacional previstas na stack e presentes nas dependências. As operações críticas usam SQL explícito via JDBC/JdbcClient. |
| JDBC — Java Database Connectivity | Interface Java de comunicação com bancos de dados. O JdbcClient é utilizado nas consultas e operações SQL, incluindo os locks explícitos. |
| PostgreSQL | Sistema gerenciador de banco de dados relacional utilizado na persistência transacional dos lançamentos, usuários, dias financeiros e saldos. |
| Flyway | Ferramenta de controle e aplicação de migrations versionadas nos bancos de cada serviço. |
| Maven / Maven Wrapper | Ferramenta Java de build e gerenciamento de dependências, com wrapper que fixa e prepara a versão utilizada no projeto. |
| BOM — Bill of Materials | Conjunto gerenciado de versões de dependências. O BOM do Spring Boot e os ajustes documentados orientam a compatibilidade e a remediação de bibliotecas. |
| Angular / TypeScript / Node.js / npm | Angular implementa a interface em TypeScript. Node.js e npm fornecem o ambiente de build, testes e gerenciamento de dependências; o Nginx final não precisa de Node.js. |
| Lockfile (`package-lock.json`) | Registro das versões resolvidas das dependências npm, utilizado para instalações reproduzíveis e análise de vulnerabilidades. |
| Nginx | Servidor HTTP que disponibiliza os arquivos estáticos do frontend e atua como proxy reverso das APIs públicas. |
| Imagem / Contêiner Docker / Dockerfile | Dockerfile define a construção da imagem; imagem empacota a aplicação e dependências; contêiner é sua instância em execução. O nível Contêiner do C4 tem significado arquitetural, não necessariamente Docker. |
| Docker Compose / Profile / Volume | Compose define a execução local de serviços, redes e volumes. Perfis habilitam ferramentas opcionais; o volume preserva os dados PostgreSQL entre recriações. |
| Quick Start / Provisionamento | Procedimentos reproduzíveis para criar configuração, senhas, chaves, usuários demonstrativos e iniciar o ambiente. |
| Git / Branch / PR / Conventional Commits | Git versiona código e arquitetura; branches isolam alterações, PRs permitem revisão e integração, e Conventional Commits padroniza mensagens como `feat:`, `fix:` e `docs:`. |
| CI/CD — Continuous Integration / Continuous Delivery / GitHub Actions | Integração e entrega contínuas automatizam builds, testes e preparação de entregas. O GitHub Actions executa o pipeline em jobs e steps, sem deploy em produção. |
| Quality Gate | Condição de aprovação que bloqueia o avanço quando requisitos de qualidade ou segurança definidos não são atendidos. |
| Build Cache / BuildKit | Reutilização de dependências e etapas de construção para reduzir downloads e tempo de build Docker, preservando as verificações obrigatórias. |
| Definition of Done (DoD) | Conjunto de critérios utilizados para considerar um incremento concluído, incluindo validação, atualização de artefatos, revisão e versionamento. |
| WSL2 — Windows Subsystem for Linux 2 | Ambiente Linux utilizado no Windows para desenvolvimento e execução local da demonstração com Docker Desktop. |

## 9. DevSecOps and Observability

| Termo | Definição no contexto da solução |
|---|---|
| DevSecOps | Integração de práticas de desenvolvimento, segurança e operação ao ciclo de entrega, incluindo testes, scanners, métricas e tratamento formal de riscos. |
| Observabilidade / Correlation ID / SLF4J / Logback | Compreensão do estado do sistema por sinais operacionais. IDs de correlação permitem associar requisições e eventos; SLF4J e Logback registram os logs. |
| Health Check / Spring Boot Actuator | Health checks verificam a saúde dos serviços. Actuator disponibiliza endpoints operacionais de saúde e métricas quando habilitados e protegidos. |
| Micrometer / Prometheus / Scrape / Grafana | Micrometer instrumenta métricas; Prometheus realiza coleta periódica (scrape); Grafana exibe os indicadores em dashboard. O perfil é opcional e possui proteção de acesso. |
| Error Rate (Taxa de erros) | Proporção de requisições que resultam em erro. O dashboard acompanha erros HTTP 5xx das APIs públicas. |
| Gitleaks / Trivy | Scanners de segredos nos arquivos e histórico Git e de vulnerabilidades nos inventários de dependências, respectivamente. |
| CVE — Common Vulnerabilities and Exposures | Identificador padronizado de uma vulnerabilidade divulgada, utilizado para rastrear e delimitar os achados de segurança. |
| SBOM — Software Bill of Materials / CycloneDX | Inventário dos componentes e versões do software. CycloneDX é o formato utilizado para representar o runtime Java analisado pelo Trivy. |
| Dependência transitiva | Biblioteca incorporada indiretamente por outra dependência, como as bibliotecas utilizadas pelo toolchain Angular. |
| Runtime / Build-time | Runtime corresponde aos componentes necessários à execução; build-time, às dependências usadas na construção e testes. A distinção orienta a avaliação de exposição. |
| Severidade de vulnerabilidade | Classificação de gravidade do achado, como Critical, High, Medium e Low. Não equivale automaticamente à explorabilidade no contexto concreto da aplicação. |
| Remediação | Tratamento destinado a eliminar ou reduzir vulnerabilidades, como atualizações compatíveis de dependências e validação após a mudança. |
| Controle compensatório | Medida que reduz a exposição a um risco ainda não eliminado, como restrição de rotas, serviços isolados e ausência de credenciais de deploy no build. |
| Risco residual | Risco que permanece após a adoção de medidas de tratamento. Requer acompanhamento, revisão e eventual aceitação formal. |
| Gate estrito / Gate demonstrativo | O modo estrito bloqueia achados High/Critical. O modo demonstrativo reconhece apenas exceções exatas, temporárias e aprovadas pelo ADR-015, mantendo bloqueios para novos achados, expiração ou inventário inválido. |

## Related Artifacts

- [Architecture Vision](business/architecture-vision.md)
- [Business Architecture and Requirements](requirements/requirements.md)
- [Solution Strategy and Target Architecture](04-solution-strategy.md)
- [Architecture Repository](../architecture/README.md)
- [Quality and Performance](quality-and-performance.md)
- [DevSecOps and Observability](devsecops-and-observability.md)
- [Architecture Assessment and Defense](architecture-assessment.md)
