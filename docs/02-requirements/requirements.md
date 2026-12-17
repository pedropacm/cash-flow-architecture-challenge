# Business Architecture and Requirements

## 1. Business Capabilities and Functional Domains

| ID | Business Capability | Functional Domain | Description |
|----|---------------------|-------------------|-------------|
|BC-001|Gestão de lançamentos|Lançamentos|Registrar movimentações financeiras|
|BC-002|Consolidado diário|Consolidado|Calcular saldo consolidado|
|BC-003|Relelatórios financeiros|Consolidado|Gerar relatórios do saldo consolidado|
|BC-004|Gestão Usuários|Usuários|Gerir e autenticar usuários do serviço|

## 2. Functional Requirements

| ID | Capability | Requirement | Priority | Source | Acceptance Criteria |
|----|------------|-------------|----------|--------|---------------------|
|FR-001|BC-001|Lançar crédito|Must|Derivado|Satisfazer BR-002 e BR-004|
|FR-002|BC-001|Lançar débito|Must|Derivado|Satisfazer BR-002 e BR-004|
|FR-003|BC-002|Calcular saldo consolidado|Must|Explícito|Criar um saldo consolidado para um dado dia|
|FR-004|BC-003|Criar relatório consolidado|Must|Derivado|Retornar via API saldo, saldo anterior, créditos e débitos por dia|
|FR-005|BC-003|Criar relatório saldo parcial|Could|Derivado|Retornar via API saldo, saldo anterior, créditos e débitos do dia vigente|
|FR-006|BC-003|Criar relatório auditoria|Could|Derivado|Retornar via API saldo, saldo anterior, detalhado de créditos e detalhado de débitos por dia|
|FR-007|BC-004|Gerenciar usuário|Could|Derivado|Satisfazer BR-006|
|FR-008|BC-004|Login|Must|Derivado|Autenticar usuário|
|FR-009|BC-004|Habilitar funcionalidades por perfil|Could|Derivado|Funcionário pode realizar lançamentos; Contador pode realizar lançamentos, consultar relatórios e auditar movimentações; Gestor pode consultar relatórios.|

## 3. Non-functional Requirements

| ID | Quality Attribute | Requirement | Source | Acceptance Criteria |
|----|-------------------|-------------|--------|---------------------|
|NFR-001|Isolamento|Isolamento entre Lançamentos e Consolidado|Explicito|A realização de lançamentos válidos enquanto o serviço de consolidado estiver indisponível|
|NFR-002|Performance|Carga de 50 requisições/segundo|Explicito|Suportar carga de 50 requisições/segundo para o serviço consolidado. Avaliar juntamente com NFR-003 sob mesmo cenário de estresse|
|NFR-003|Performance|Tolerancia de perda de requisições|Explicito|Perda máxima de 5% das requisições para o serviço consolidado. Avaliar juntamente com NFR-002 sob mesmo cenário de estresse|
|NFR-004|Integridade|Congelamento de dados|Derivado|Dados já consolidados (histórico) não podem ser modificados. BR-004, BR-005|


## 4. Business Rules and Scope Decisions

| ID | Rule or Decision | Rationale | Source |
|----|------------------|-----------|--------|
|BR-001|Um lançamento é caracterizada por: user, date, creation_date, value (positivo ou negativo), nature (CREDITO ou DEBITO) e description |Informações pertinentes a um lançamento financeiro|Decisão de escopo|
|BR-002|Um lançamento válido é caracterizado pelo preenchimento obrigatório de todos os campos, pela data financeira ser igual ou posterior ao dia vigente, pelo respectivo dia financeiro estar aberto e pelo valor ser positivo para créditos e negativo para débitos.|Como validar um lançamento sem depender da disponibilidade do Serviço Consolidado.|Decisão de escopo|
|BR-003|O saldo consolidado considera o saldo acumulado do dia anterior|Definição do cálculo do saldo|Decisão de escopo|
|BR-004|Alterações e cancelamentos de Lançamentos não são permitidos. Lançamentos novos são permitidos apenas para o dia vigente e dias futuros|Vigência de um lançamento|Decisão de escopo|
|BR-005|A consolidação do saldo deve acontecer diariamente, a partir da 0h local, ou no próximo momento em que os recursos necessários estiverem disponíveis. Dias pendentes devem ser processados em ordem cronológica.|Consolidação e recuperação de saldo.|Decisão de escopo|
|BR-006|A gestão de usuários se dará por um CRUD mais a autenticação por login e senha|Gestão de usuários|Decisão de escopo|
|BR-007|Uma requisição válida será considerada perdida quando não receber uma resposta de sucesso dentro do tempo limite estabelecido, incluindo timeouts, falhas de comunicação e respostas HTTP de erro|Requisições válidas |Decisão de escopo|
|BR-008|Usuários são caracterizados por: nome, email, login, senha e perfil |Definição de Usuário|Decisão de escopo|
|BR-009|A consolidação definitiva de um dia somente poderá ocorrer após o encerramento do respectivo dia financeiro e a conclusão das transações de lançamento anteriormente admitidas para aquela data.|Garantir a integridade do saldo consolidado.|Decisão de escopo|
|BR-010|Todos os serviços deverão utilizar uma configuração comum de fuso horário para determinar o dia financeiro|Disposições gerais|Decisão de escopo|
|BR-011|O saldo inicial no primeiro dia de operação deverá ser zero |Consolidação de saldo|Decisão de escopo|
|BR-012|Todos os dias, a partir da data de início da operação financeira, devem gerar um saldo consolidado, independentemente da quantidade de movimentações.|Consolidação de dias sem movimentações.|Decisão de escopo|


## 5. References

- [Introduction and Goals](../01-architecture-vision/architecture-vision.md)
- [Context and Scope](../01-architecture-vision/context-and-scope.md)
- [Assumptions](assumptions-and-constraints.md)
- [Architecture Principles](../00-foundation/architecture-principles/README.md)
