# 01 — Introduction and Goals

## 1.1 Business Context

Uma empresa precisa aprimorar a sua gestão. É gerado diariamente um volume de informações a serem processadas, inclusive com picos em momentos de grande movimento. A iniciativa busca melhorar a eficiência da gestão do fluxo de caixa e melhor visualização dos resultados financeiros.

## 1.2 Business Problem

A empresa tem a necessidade de uma solução de fluxo de caixa capaz de atender a sua demanda, gerir os dados e gerar insights. 

## 1.3 Business Needs

A empresa fazer o registro das movimentações financeiras adequadamente e obter relatórios para acompanhamento dos resultados.

## 1.4 Business Goals

| ID | Goal | Rationale | Expected Outcome | Source |
|----|------|-----------|------------------|--------|
|BG-001|Registrar movimentações financeiras|Evitar perda de informações|Controle financeiro|Derivado|
|BG-002|Obter o saldo consolidado atualizado|Acompanhar a evolução do saldo|Acompanhamento financeiro|Derivado|

## 1.5 Expected Business Value

Maior controle sobre receitas e despesas. Acompanhar a evolução dos resultados financeiros ao longo do tempo.

## 1.6 Requirements Overview

| Tipo | Requisito |
|------|-----------|
|Funcional|Registrar lançamentos|
|Funcional|Calcular consolidado diário|
|Funcional|Gerar relatório consolidado|
|Não funcional|Instabilidades na consolidação diária do fluxo de caixa não podem afetar o lançamento de movimentações financeiras|
|Não funcional|Suportar carga de 50 requisições/segundo para o serviço consolidado diário|
|Não funcional|Perda máxima de 5% das requisições para o serviço consolidado diário|

## 1.7 Architecture Quality Goals

Os objetivos de qualidade e seus critérios de avaliação
estão definidos nos requisitos não funcionais
(NFR-001 a NFR-004).

- [Quality Requirements](requirements/requirements.md)

## 1.8 Stakeholders

- [Stakeholder Catalog](business/stakeholders.md)

## 1.9 Success Criteria

O sucesso da solução é avaliado pelo atendimento aos
requisitos obrigatórios e pelos resultados dos cenários
de validação funcional, integridade, resiliência
e desempenho.

- [Architecture Assessment](architecture-assessment.md)

## 1.10 Related Artifacts

- [Architecture Vision](business/architecture-vision.md)
- [Architecture Constraints](02-architecture-constraints.md)
- [Context and Scope](03-context-and-scope.md)
- [Assumptions and Open Questions](requirements/assumptions.md)