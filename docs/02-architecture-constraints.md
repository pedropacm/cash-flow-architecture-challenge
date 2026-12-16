# 02 — Architecture Constraints

## Technical Constraints

| ID | Constraint | Source | Architectural Impact |
|----|------------|--------|----------------------|
|CST-001|Instabilidades na consolidação diária do fluxo de caixa não podem afetar o lançamento de movimentações financeiras|Especificação do desafio|Limita a arquitetura e a implantação do sistema|
|CST-002|O serviço de consolidado diário pode ter no máximo 5% de perda de requisições|Especificação do desafio|Limita a arquitetura, a implantação e a observabilidade do sistema|
|CST-003|O serviço de consolidado diário deve responder a uma carga de até 50 requisições por segundo|Especificação do desafio|Limita a arquitetura, a implantação e a observabilidade do sistema|
|CST-004|O serviço de consolidado diário deve atualizar o saldo todos os dias|Especificação do desafio|Limita a arquitetura, a implantação e a observabilidade do sistema|

## Organizational Constraints

| ID | Constraint | Source | Architectural Impact |
|----|------------|--------|----------------------|

## Regulatory and Legal Constraints

## Project and Delivery Constraints

## References