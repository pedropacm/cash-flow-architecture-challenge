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
|FR-001|BC-001|Lançar crédito|Must|Derivado|Criar um novo crédito|
|FR-002|BC-001|Lançar débito|Must|Derivado|Criar um novo débito|
|FR-003|BC-002|Calcular saldo consolidado|Must|Explícito|Criar um saldo consolidado para um dado dia|
|FR-004|BC-003|Criar relatório consolidado|Must|Derivado|Exportar saldo, saldo anterior, créditos e débitos por dia|
|FR-005|BC-003|Criar relatório saldo parcial|Could|Derivado|Exportar saldo, saldo anterior, créditos e débitos do dia vigente|
|FR-006|BC-003|Criar relatório auditoria|Should|Derivado|Exportar saldo, saldo anterior, detalhado de créditos e detalhado de débitos por dia|
|FR-007|BC-004|Adicionar/remover usuário|Must|Derivado|Adicionar/remover usuário|
|FR-008|BC-004|Login|Must|Derivado|Autenticar usuário|
|FR-009|BC-004|Habilitar funcionalidade por perfil|Could|Derivado|Habilitar funcionalidades para usuários: Funcionário, Contador e Gestor|

## 3. Non-functional Requirements

| ID | Quality Attribute | Requirement | Source | Acceptance Criteria |
|----|-------------------|-------------|--------|---------------------|
|NFR-001|Isolamento|Isolamento entre Lançamentos e Consolidado|Explicito|Instabilidades na consolidação diária do fluxo de caixa não podem afetar o lançamento de movimentações financeiras|
|NFR-002|Performance|Carga de 50 requisições/segundo|Explicito|Suportar carga de 50 requisições/segundo para o serviço consolidado|
|NFR-003|Performance|Tolerancia de perda de requisições|Explicito|Perda máxima de 5% das requisições para o serviço consolidado|
|NFR-004|Integridade|Congelamento de dados|Derivado|Dados já consolidados (histórico) não podem ser modificados|


## 4. Business Rules and Scope Decisions

| ID | Rule or Decision | Rationale | Source |
|----|------------------|-----------|--------|
|BR-001|Um lançamento é caracterizada por: user, date, creation_date, value (positivo ou negativo), nature (CREDITO ou DEBITO) e description |Informações pertinentes a um lançamento financeiro|Decisão de escopo|
|BR-002|Um lançamento válido é caracterizado pelo preenchimento obrigatório de todos os campos, a data ainda não ter sido consolidada, o valor ser positivo para créditos e negativo para débitos|Como validar um lançamento|Decisão de escopo|
|BR-003|O saldo consolidado considera o saldo acumulado do dia anterior|Definição do cálculo do saldo|Decisão de escopo|
|BR-004|Lançamentos novos, alterações e cancelamentos são permitidos apenas para dias ainda não consolidados, o que inclui o dia vigente e dias futuros|Vigência de um lançamento|Decisão de escopo|
|BR-005|A consolidação do saldo deve acontecer diariamente, a partir da 0h local|Consolidação de saldo|Decisão de escopo|
|BR-006|A gestão de usuários se dará por um CRUD mais a autenticação por login e senha|Gestão de usuários|Decisão de escopo|
|BR-007|O timeout HTTP caracteriza uma requisição perdida|Requisições válidas |Decisão de escopo|
|BR-008|Usuários são caracterizados por: nome, email, login, senha e perfil |Definição de Usuário|--------|




## 5. References

- [Introduction and Goals](../01-introduction-and-goals.md)
- [Context and Scope](../03-context-and-scope.md)
- [Assumptions](assumptions.md)
- [Architecture Principles](../../architecture/principles/README.md)