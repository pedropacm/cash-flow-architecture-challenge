# 03 — Context and Scope

## 3.1 Business Context

Uma empresa precisa aprimorar a sua gestão. É gerado diariamente um volume de informações a serem processadas, inclusive com picos em momentos de grande movimento. A iniciativa busca melhorar a eficiência da gestão do fluxo de caixa e melhor visualização dos resultados financeiros.    

## 3.2 System Context

O Sistema de Fluxo de Caixa é responsável pelo controle da movimentação financeira da empresa. Ele receberá todos os lançamentos de créditos e débitos, fará o balanço e disponibilizará relatórios com os resultados.

| External Entity | Type | Interaction | Purpose |
|-----------------|------|-------------|---------|
|Funcionário|Person|Realiza lançamento|Registrar movimentação financeira|
|Contador|Person|Realiza lançamento, audita valores, visualiza relatórios|Conferir e validar os dados financeiros|
|Gestor|Person|Visualiza relatórios|Acompanhar os resultados financeiros|

## 3.3 In Scope

O projeto cobrirá os requisitos pertinentes aos lançamentos financeiros e geração de relatório. De forma complementar, para garantir cenários de uso fim-a-fim, também serão contemplados requisitos referentes a usuários e, opcionalmente, auditoria. 

## 3.4 Out of Scope

Integração com qualquer serviço externo. Requisitos que vinculem resultados financeiros a objetivos da empresa ou semelhantes.

## 3.5 Architecture Scope

| Architecture Domain | Scope | Depth |
|---------------------|-------|-------|
|Business|Registro de movimentações financeiras e consolidação de relatórios|Conceptual, Logical|
|Data|Informações de movimentações financeiras, relatórios consolidades, eventos do sistema e ações dos usuários|Conceptual, Logical, Physical|
|Application|Responsabilidades, serviços, interfaces e interações da solução|Conceptual, Logical, Physical|
|Technology|Infraestrutura, ambientes de execução e implantação|Logical, Physical|

## 3.6 Delivery Scope

| ID | Deliverable | Description | Completion Criteria |
|----|-------------|-------------|---------------------|
| DEL-001 | Architecture Documentation | Documentação da arquitetura proposta. | Domínios em escopo documentados e revisados. |
| DEL-002 | Working Application | Implementação funcional da solução de fluxo de caixa | Funcionalidades comprometidas operacionais. |
| DEL-003 | Automated Tests | Conjunto de testes automatizados. | Cenários críticos validados. |
| DEL-004 | Deployment Environment | Ambiente para execução da solução. | Solução executável seguindo instruções documentadas. |
| DEL-005 | Operational Documentation | Documentação de operação da solução. | Procedimentos de operação e diagnóstico documentados. |

## 3.7 External Dependencies

## 3.8 Open Questions