# Data Architecture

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

Na implementação, Spring Data JPA usa Hibernate para mapear as contas dos usuários. Spring JDBC (`JdbcClient`) executa o SQL de lançamentos, calendário e saldos. Ambos usam o driver PostgreSQL. Flyway aplica migrações com credenciais de migração, e a conta de execução de Lançamentos tem permissões distintas. Os valores financeiros usam `BigDecimal` e `numeric`, o frontend preserva o decimal no JSON. [Migrações e contratos](../05-implementation/financial-entries.md), [Consolidado](../05-implementation/consolidation.md).
