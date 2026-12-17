# Consolidation service

Consolidado possui saldos diários, progresso e registros de divergência. Fecha e lê dias encerrados por M2M, valida os valores com sinal e persiste o saldo antes de avançar. O saldo final soma o anterior, créditos positivos e débitos negativos.

## Configuration

Configure `FINANCIAL_START_DATE` em ISO antes da primeira execução. Para dados existentes, use uma data igual ou anterior à movimentação mais antiga. A configuração que omitir lançamentos faz Lançamentos recusar a inicialização. Ambos os bancos fixam data inicial e `FINANCIAL_ZONE`. Compose fornece os mesmos valores, e as chamadas M2M enviam `X-Financial-Calendar` para detectar divergência antes de fechar ou ler.

Configure privadamente `ENTRIES_SERVICE_PASSWORD` em Consolidado e o hash BCrypt `ENTRIES_SERVICE_PASSWORD_HASH` em Lançamentos. Consolidado recebe somente a chave pública e valida JWT localmente. Produção requer HTTPS e rotas internas privadas.

O ambiente local usa um scheduler. Ele executa na inicialização, à meia-noite local e 60 s após retornar de cada execução periódica. A conexão HTTP tem timeout padrão de 500 ms e a chamada, 5 s. Falhas transitórias permitem mais duas tentativas, em 5 e 15 s. Após esgotá-las, a data fica pendente. Propriedades `CONSOLIDATION_*` permitem ajustar esses valores.

## Reports

- `GET /api/v1/financial-balance/report/d1` retorna o saldo armazenado do dia anterior ou HTTP 404.
- `GET /api/v1/financial-balance/report/period?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD` retorna saldos verificados do período inclusivo em ordem de data. Período sem resultados retorna HTTP 204.
- As rotas exigem JWT de `CONTADOR` ou `GESTOR`. Elas consultam o banco do Consolidado mesmo que Lançamentos esteja fora do ar. Cada saldo expõe `id`, `date`, `previousBalance`, `balance`, `credits` e `debits`.
- OpenAPI e Swagger UI ficam em `/v3/api-docs` e `/swagger-ui.html`.

## Divergence handling

Se um saldo divergir do cálculo, o serviço persiste um registro em `consolidation_divergence` com valor esperado e efetivo. O saldo original permanece inalterado. O scheduler bloqueia o avanço, inclusive após reinício, e os relatórios excluem datas a partir da primeira divergência. Investigue as evidências e os lançamentos antes de planejar o reparo. O serviço não oferece reparo automático.

## Verify

```sh
(cd backend && ./mvnw -B -ntp verify)
```

Os testes usam PostgreSQL descartável. A integração do Consolidado usa o cliente HTTP real contra um endpoint controlado e verifica recuperação cronológica, retentativas, idempotência, imutabilidade, bloqueio por divergência e autorização JWT local.

Na execução M8.4 passaram 15 testes unitários e 18 testes de integração PostgreSQL nos dois serviços. A execução não incluiu limiares de carga ou CI hospedado.

O Compose descartável verificou a consolidação no startup contra a API M2M real. Crédito de 10,12345 e débito de −2,001 produziram saldo de 8,12245. O D-1 autenticado continuou acessível após a parada de Lançamentos. Os recursos descartáveis e suas credenciais foram removidos.
