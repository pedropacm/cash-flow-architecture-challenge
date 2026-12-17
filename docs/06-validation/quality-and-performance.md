# Quality and performance

## Reproduce

Execute na raiz do projeto com os [pré-requisitos do Quick Start](../../README.md#quick-start). Informe um diretório de evidência novo para cada execução.

```sh
bash tests/quality/run-compose.sh /tmp/cashflow-quality-run
(cd backend && ./mvnw -B -ntp verify)
```

O [script Compose](../../tests/quality/run-compose.sh) copia o projeto para um diretório temporário, usa o [setup](../../scripts/setup-local.sh) e o [provisionamento de demonstração](../../scripts/provision-demo-users.sh), e cria projeto único com portas de loopback efêmeras. Remove apenas seus recursos temporários. A coleta guarda ambiente, falha, retorno, sumário e log k6 e dois snapshots do timer. O JWT fica em arquivo privado fora da coleta e é eliminado com o projeto temporário.

## Acceptance and measurement

- **NFR-001.** Suba serviços saudáveis com o scheduler pausado para deixar o dia histórico pendente. Pare somente o Consolidado. A [sonda](../../tests/quality/probe.py) verifica indisponibilidade de D-1, faz novo login, cria crédito e débito e lê ambos por ID pelo Nginx. Ao religar Consolidado com scheduler, verifique a regularização do dia pendente e a preservação dos movimentos de hoje, que não compõem D-1.
- **NFR-002 e NFR-003.** O [k6](../../tests/quality/report-d1.js) usa JWT obtido antes da carga. São 50 iterações/s por 60 s, 110 VUs pré-alocados, uma consulta D-1 por iteração via Nginx, timeout de 2 s e sem redirecionamentos. Sucesso exige 200, ID, data e totais exatos. Contabilize separadamente falha HTTP, comunicação, timeout, conteúdo e iteração descartada, com saldo de 3.000 planejadas e mínimo de 2.850 sucessos.
- **Latência.** O tempo de cliente cobre a chamada inteira. O tempo HTTP soma envio, espera e recepção. A diferença de contagem e tempo entre snapshots do timer Micrometer `http.server.requests`, filtrado por GET D-1, produz a média de processamento interno no Consolidado. A máxima móvel também inclui preflight. O timer exclui Nginx e o trabalho fora da observação Spring Boot e permite avaliar o orçamento de 1,5 s. O [override Compose de teste](../../tests/quality/compose.yaml) habilita o endpoint restrito ao gestor.
- **NFR-004.** Reutilize as suítes de [Lançamentos](../../backend/entries/src/test/java/com/cashflow/entries/entry/FinancialEntriesIT.java) e [Consolidado](../../backend/consolidation/src/test/java/com/cashflow/consolidation/balance/ConsolidationIT.java) para contenção por linha, timeout e retentativa, imutabilidade, recuperação cronológica, replay e bloqueio de divergência após reinício.

## Results

### NFR-001 — Passed

Em 16/12/2026, apenas Consolidado foi interrompido. Lançamentos, Nginx e PostgreSQL ficaram ativos. D-1 retornou 502 pelo proxy, e um novo login retornou 200. Crédito de 19,87501 e débito de −7,12509 foram aceitos com 201 e lidos por ID com 200 e precisão exata antes e após a retomada.

Com o scheduler reativado, D-1 de 15/12/2026 retornou 200. Saldo anterior zero, créditos 125,50, débitos −25,25 e saldo final 100,25. O dia pendente foi consolidado, e os dois lançamentos de hoje permaneceram intactos.

### NFR-004 — Passed in the existing PostgreSQL tests

Passaram 15 testes unitários e 19 de integração. Enquanto o fechamento aguardava um lock de escrita admitida, uma escrita do dia seguinte foi concluída. A escrita admitida apareceu na leitura após fechamento. O teste rejeitou o lançamento retroativo e retornou o mesmo registro no replay. Outro teste manteve o lock exclusivo até HTTP 503 e verificou retentativa com a chave original após rollback. Escritas concorrentes com a mesma chave gravaram uma linha. O papel de execução não pode atualizar, excluir nem truncar lançamentos.

No Consolidado, replay idêntico preserva o saldo, update é negado e uma divergência persistida bloqueia dias seguintes, mesmo após reinício. São verificações determinísticas. Medição de escrita sustentada e distribuição de contenção sob fechamento ficaram fora do benchmark de leitura.

### NFR-002 and NFR-003 — Load results

**Ambos passaram.** Em 16/12/2026 entre 20h34 e 20h35 BRT, o k6 2.4.0 concluiu o ensaio pelo Nginx em 60,001 s.

| Measure | Result |
|---|---:|
| Scheduled / attempted | 3,000 / 3,000 |
| Confirmed successes | 3,000 (100%) |
| Losses | 0 (0%) |
| HTTP / communication / timeout / content failures | 0 / 0 / 0 / 0 |
| Dropped iterations | 0 |
| Effective throughput over the scheduled window | 50 successful requests/s |
| Acceptance | 3,000 successes ≥ 2,850 required |

| Latency (ms) | p50 | p95 | p99 | Maximum |
|---|---:|---:|---:|---:|
| k6 client wall clock | 4.00 | 7.00 | 9.00 | 29.00 |
| k6 HTTP duration | 3.73 | 6.93 | 8.63 | 27.07 |

O timer Spring foi de 3 para 3.003 observações e acumulou 7,8311 s nas 3.000 adicionais, média de **2,61 ms**. A máxima móvel de **96,81 ms** já incluía o preflight e não mudou. Ela limita o processamento medido abaixo do orçamento de 1.500 ms. A máxima de cliente de 29 ms usa janela e escopo distintos. Isso não estabelece capacidade produtiva ou um deadline rígido.

**Ambiente.** Docker Desktop 29.10.1, Compose 5.8.1, WSL2 Linux x86-64 kernel 6.18.58.1. A engine tinha 10 CPUs lógicas Intel Core i5-13450HX e 8.329.064.448 bytes. Gerador e serviços dividiram engine e bridge privada. PostgreSQL 17.7 com defaults do Compose. O ensaio consultou um D-1 persistido via HTTP sem carga concorrente gerada. Login e testes de integridade ocorreram antes da carga.

Na primeira tentativa, o PostgreSQL não conseguiu ler o SQL montado devido aos modos da cópia temporária. O script passou a preservar os modos originais e o ensaio concluído usou os mesmos critérios. [k6](evidence/m9/k6-report.json), [ambiente](evidence/m9/environment.txt), [timer antes](evidence/m9/server-before.json) e [depois](evidence/m9/server-after.json), [estado](evidence/m9/outage-services.json), [falha](evidence/m9/outage.json) e [recuperação](evidence/m9/recovery.json). IDs de registros e detalhes de containers foram removidos dos arquivos públicos. Credenciais e tokens ficaram fora da coleta.

## Raw test evidence

As medições originais estão no [diretório de evidências M9](evidence/m9/).

A [revalidação pós-remediação M12](../09-final-assessment/architecture-assessment.md#post-remediation-outage-and-load) possui coleta própria.
