## AP-005 — Rastrebilidade e Consistência

### Statement

Todas as regras de negócio do sistema, especialmente as que fazem parte do problema principal resolvido no projeto, devem estar cobertas por testes e qualquer mudança arquitetural com potencial impacto deve justificada.

Os dados de produção do sistema devem ser aderentes a LGPD e passíveis de auditoria com o registro de todas as alterações em informações financeiras, sensíveis ou privadas.

### Rationale

Ter a capacidade de rastrear e validar as informações críticas do sistema.

### Implications

- Manter estrutura de testes suficiente para dar garantias às regras de negócio.
- Monitorar a operação do sistema coletando as métricas e eventos pertinentes
- Manter perfis e níveis de acesso a funcionalidades e dados conforme necessário.
- Manter aderência aos requisitos de segurança e manter revisões periódicas. 