# Application Architecture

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
|AU-003|Módulo de usuários|Autenticação, leitura de perfis e emissão de tokens JWT|Usuários|Integrado ao Serviço de lançamentos|
|AU-004|Frontend|Interface com o Usuário|Frontend|Independente|

[Diagramas e fluxos](diagrams/current-system.md), [arquitetura de dados](data-architecture.md), [integração](integration-and-api-strategy.md), [tecnologia](technology-architecture.md), [deployment](deployment-architecture.md), [decisões](../08-architecture-governance/decisions/README.md).
