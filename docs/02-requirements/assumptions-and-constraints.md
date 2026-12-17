# Premissas e restrições

## Assumptions

| ID | Assumption | Rationale | Impact if Invalid | Status |
|----|------------|-----------|-------------------|--------|
|ASM-001|O sistema fará gestão mínima de usuários e autenticação|A identificação de usuários é necessária para o registro das ações e a especificação não prevê integrações com provedores de identidade externos.|Impossibilidade de demonstrar a solução|Proposed|
|ASM-002|O registro das movimentações financeiras será realizado por um usuário|A especificação não prevê integrações com serviços externos que forneçam estas informações.|Alteração de escopo da arquitetura|Proposed|

## Restrições confirmadas

| Dimensão | Restrição e impacto |
|---|---|
| Técnica | Lançamentos permanece operacional durante indisponibilidade do Consolidado (NFR-001). A persistência mantém integridade decimal e histórico imutável (NFR-004). O modelo utiliza o calendário financeiro comum (BR-010). |
| Entrega | Escopo Must validado no ambiente demonstrativo. O Docker Compose, os artefatos e os testes reproduzíveis documentam a entrega local. O ADR-015 condiciona sua aceitação temporária e proíbe a implantação da versão em produção. |
| Organizacional | Padrões corporativos obrigatórios, provedor preferencial, modelo de suporte e SLAs organizacionais não foram informados. |
| Regulatória e legal | Regras específicas de retenção, residência e classificação de dados não foram fornecidas. Validar com as áreas responsáveis antes de qualquer produção. |
| Escopo | Nenhum legado ou integração de negócio foi identificado. A gestão mínima de usuários usa provisionamento e login local. |

[Escopo e questões abertas](../01-architecture-vision/context-and-scope.md), [requisitos](requirements.md), [ADR-015](../08-architecture-governance/decisions/015-temporary-local-demo-vulnerability-acceptance.md).
