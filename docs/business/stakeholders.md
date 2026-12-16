# Stakeholders and Architecture Concerns

## Stakeholder Catalog

| ID | Stakeholder | Role | Interests | Influence | Source |
|----|-------------|------|-----------|-----------|--------|
|STK-001|Comerciante|Resonsável pela gestão da empresa e aprovação de investimentos|Informações claras, objetivas e assertivas sobre a saúde financeira da empresa|Very High|Especificação do desafio|
|STK-002|Equipe de Contabilidade|Responsável por conferir e validar as informações contábeis da empresa|Garantir que as informações contábeis estejam corretas e consistentes|High|Inferência|
|STK-003|Funcionários|Realizam lançamentos de despesas e receitas|Realizar lançamentos financeiros de forma simples, rápida e evitando ações repetitivas|Low|Inferência|

## Architecture Concerns

| ID | Stakeholder ID | Concern | Priority | Source |
|----|----------------|---------|----------|--------|
|CON-001|STK-001|Que a estrategia da empresa e as metas financeiras estão alinhadas|Medium|Inferência|
|CON-002|STK-001|Que a empresa consiga atingir os resultados financeiros planejados|Low|Inferência|
|CON-003|STK-001, STK-002|O relatório financeiro é atualizado diariamente|Critical|Especificação do desafio|
|CON-004|STK-002|Conseguir conferir facilmente os dados em caso de auditoria|Critical|Inferência|
|CON-005|STK-003|Não perder as informações inseridas em caso de instabilidade do sistema|Critical|Especificação do desafio|
|CON-006|STK-003|Gastar o menor tempo possível para fazer os lançamentos financeiros diário|High|Inferência|

## Engagement Strategy

| Stakeholder ID | Communication needs | Engagement mechanism |
|----------------|---------------------|----------------------|
|STK-001|Oportunidades, valor gerado, custos projetados, riscos, alternativas de soluções|Entrevistas, Relatório Executivo e Demonstrações do Produto|
|STK-002|Oportunidades, valor gerado, riscos, alternativas de soluções, processos operacionais, controle e tratamento de dados|Entrevistas, Pesquisa de Usuário, Workshops e Revisão de Arquitetura|
|STK-003|Oportunidades, valor gerado, processos operacionais e tratamento de dados|Entrevistas e Pesquisa de Usuário|

## Open Questions