# DevSecOps and observability

## Local monitoring

Inicie pelo [Quick Start](../../README.md#quick-start). Com o projeto `.env` rodando, habilite o perfil opcional:

```sh
bash scripts/setup-observability.sh
docker compose --env-file .env --env-file .env.observability --profile observability up -d
```

Na demonstração, substitua `--env-file .env` por `--env-file .env.demo -p cashflow-demo` e mantenha também o arquivo de observabilidade. Entre no [Grafana](http://127.0.0.1:3000) como `admin` usando a senha privada em `secrets/observability/grafana-password`. O setup preserva credenciais anteriores. Use `GRAFANA_PORT` se 3000 estiver ocupada.

O Prometheus coleta dos dois serviços a cada 10 s usando credencial Basic dedicada e sem porta publicada no host. Grafana se conecta à rede de monitoramento, responde em loopback e requer login. A coleta nos backends exige identidade dedicada e hash BCrypt configurado. Actuator expõe apenas saúde por padrão. O proxy não encaminha Actuator ou M2M. Recriar containers descarta amostras e ajustes locais de dashboard. Dashboard e fonte de dados são reprovisionados a partir dos arquivos versionados.

O painel **Cash Flow Overview** mostra disponibilidade de coleta, requisições públicas por segundo, p95, proporção de 5xx, heap e threads JVM. Gere tráfego e aguarde duas coletas antes de avaliar taxas. Em uma investigação, informe o `X-Correlation-ID` retornado e registrado por SLF4J/Logback. Preserve a confidencialidade de headers de autenticação e cookies.

- Para verificar saúde dos backends, use `/actuator/health` nas portas de loopback documentadas.
- No Grafana Explore, `up{job="cash-flow"}` igual a zero indica falha na coleta. Confira logs e arquivos de ambiente.
- Para lentidão, correlacione volume, p95 e 5xx e procure o ID nos logs. Em consolidação travada, verifique datas pendentes e divergência persistida. [Consolidado](../05-implementation/consolidation.md#divergence-handling).
- Com o perfil ativo, `python3 tests/smoke/observability.py` verifica coletas, métricas, painel autenticado, recusa de anônimo e isolamento de rotas. Ajuste `GRAFANA_PORT`, `FRONTEND_PORT`, `ENTRIES_PORT` e `CONSOLIDATION_PORT` se necessário.

## CI and security checks

O [workflow](../../.github/workflows/bootstrap.yml) executa Maven, Angular, Compose, smoke de monitoramento e verificações de segurança, publicando JUnit XML, logs dos smoke tests e relatórios dos scanners. A saída de requisições do MockMvc é desativada nos testes de autenticação. O build usa cache Maven do BuildKit e inicializa a distribuição fixada do Wrapper com até três tentativas. Os objetivos Maven rodam uma vez e seu código de saída é propagado. A configuração Java do CI reaproveita o cache entre execuções hospedadas.

```sh
bash scripts/security-review.sh secrets
(cd backend && ./build-with-wrapper.sh verify)
bash scripts/security-review.sh dependencies
```

[Gitleaks](https://github.com/gitleaks/gitleaks) verifica a árvore visível e o histórico com saída redigida. [CycloneDX Maven](https://cyclonedx.github.io/cyclonedx-maven-plugin/) inventaria runtime Java, e o lockfile npm inclui dependências de desenvolvimento. [Trivy](https://trivy.dev/docs/latest/target/sbom/) avalia os dois tipos de inventário e mantém as severidades originais. O gate estrito bloqueia HIGH/CRITICAL, falhas do scanner e inventários incompletos. Relatórios locais ficam em `test-results/security`.

A varredura se limita a bibliotecas da aplicação e à base de avisos disponível. Pacotes de sistema operacional da imagem e alcance em runtime exigem verificação própria. Produção depende de TLS, perímetro privado e rotação de segredos. [Segurança proposta](production-security.md).

## API access and corporate gateway evolution

Springdoc publica contratos nas portas de loopback dos backends em `/v3/api-docs`. Rotas de negócio usam URI `/api/v1`, emissão central de JWT RS256 e validação local de assinatura, emissor, audiência, validade e perfil. Lançamentos usa Basic para emitir o token M2M, com escopos distintos para fechar e ler o dia. Nginx encaminha somente rotas de negócio permitidas. A credencial de coleta não dá acesso às APIs de negócio.

Uma adoção futura de Apigee pode importar o OpenAPI público para compor produtos de API e quotas por consumidor. Avaliar [VerifyJWT](https://docs.cloud.google.com/apigee/docs/api-platform/reference/policies/verify-jwt-policy), [Quota](https://docs.cloud.google.com/apigee/docs/api-platform/reference/policies/quota-policy) e [SpikeArrest](https://docs.cloud.google.com/apigee/docs/api-platform/reference/policies/spike-arrest-policy). Preservar RBAC e validações no backend, correlação, idempotência e respostas RFC 9457. Manter M2M, chaves, Swagger de administração e endpoints de gestão privados. A entrega local usa Nginx.

## Local review evidence

- O Gitleaks do M10 não encontrou segredos na árvore e em 21 commits examinados.
- O primeiro Trivy mostrou 104 achados npm (2 critical, 51 high, 43 medium, 8 low). A varredura de filesystem não inventariava os JARs Java. Os dois CRITICAL npm eram CVE-2026-102992 em `piscina` 5.1.4 e CVE-2026-140097 em `vite` 7.3.1. A solução passou a inventariar o runtime Maven e o lockfile npm.
- O [M9](../06-validation/quality-and-performance.md#nfr-002-and-nfr-003--load-results) registra a carga histórica sem ensaio do perfil de observabilidade.
- Smoke isolado com Prometheus 3.17.0 e Grafana 13.4.0 encontrou `up=1` nos dois alvos, métricas JVM e histogramas autenticados. Credenciais inválidas ou ausentes foram negadas. Grafana mostrou seis painéis após autenticação. O proxy retornou 404 em rotas internas e de monitoramento, e ambos os fluxos de saúde e integração passaram.
- O teste de retentativa do Maven Wrapper confirmou limite de inicialização e um único build que propaga falha. O build Docker usou Maven 3.9.11 com cache compartilhado. Passaram 34 testes Maven e cinco frontend com JUnit XML. CI hospedado ficou fora daquela execução.

### Vulnerability gate result

Em 16/12/2026, o Trivy 0.68.2 examinou 105 componentes por inventário Java e 495 npm. O gate retornou código 1. A tabela exclui duplicatas por aviso, pacote e versão.

| Inventory | Critical | High | Medium | Low |
|---|---:|---:|---:|---:|
| Maven runtime dependencies, shared across the two backend services | 10 | 28 | 30 | 9 |
| npm lockfile, including development dependencies | 2 | 51 | 43 | 8 |
| Total unique findings | 12 | 79 | 73 | 17 |

Contando achados compartilhados em ambos os relatórios Java, são 22 critical e 107 high nos três arquivos. Entre os critical Java estavam CVE-2026-22732 em Spring Security Web 6.5.7, CVE-2026-41293 em Tomcat 10.1.49, CVE-2026-47884 e CVE-2026-47890 em Spring MVC 6.2.14. O Trivy apontou hashes auxiliares não suportados no SBOM e examinou as coordenadas das dependências. A varredura não estabelece alcance no código ou verifica cada digest.

A [remediação M10.1](vulnerability-remediation.md) registra atualizações compatíveis e comparação com os números históricos do M10.

### M10.2 — Temporary local demo acceptance

O [ADR-015](../08-architecture-governance/decisions/015-temporary-local-demo-vulnerability-acceptance.md) aceita exatamente 23 achados HIGH/CRITICAL na demonstração local até 16/01/2027 às 01h05 UTC (15/01/2027 às 22h05 BRT). A [política](../../infrastructure/security/adr-015.json) compara CVE, versão, ecossistema, inventário e severidade. O tar precisa continuar restrito ao desenvolvimento. `dependencies` permanece estrito. No CI, `dependencies-demo` é exclusivo da validação demonstrativa. Produção permanece proibida.

```sh
python3 -B -m unittest discover -s tests/security
bash scripts/security-review.sh dependencies-demo
# Strict baseline check. The residual findings still cause exit status 1.
bash scripts/security-review.sh dependencies
```

Os três relatórios Trivy e dois SBOMs permanecem integrais. `dependency-gate.json` registra decisão, aceite e bloqueios, com severidades originais. As quatro ocorrências CRITICAL correspondem a dois CVEs Spring MVC em ambos os serviços. As 21 ocorrências HIGH do npm são distintas. Scanner, inventário, prazo, escopo, versões ou novos achados podem bloquear a demonstração.

No M10.2, passaram dez testes do gate. A varredura local aceitou 23 achados distintos e bloqueou zero. A estrita bloqueou os mesmos 23 e retornou 1, código também observado em falha simulada do scanner. A saída fica em `test-results/security/m10.2-*/`. O workflow hospedado ficou fora dessa verificação.

## Critérios proativos de alerta

Valores iniciais propostos. O perfil local já coleta `up`, saúde, métricas HTTP, histogramas e métricas JVM, e registra eventos dos serviços. O dashboard local não configura disparos. As fontes propostas requerem instrumentação, integração ou configuração futura. Sinais de falhas no banco devem ser correlacionados com o serviço proprietário.

| Métrica | Condição de alerta | Janela | Severidade | Ação esperada |
|---|---|---|---|---|
| Disponibilidade · coleta atual | `up=0` ou sonda de saúde indisponível; confirmar com sonda externa proposta | 2 min | Crítica | Identificar alvo ou scraper, verificar dependências, acionar plantão |
| Erros HTTP · coleta atual | 5xx acima de 2%, com pelo menos 100 respostas | 5 min | Alta | Correlacionar rota, instância e logs, revisar mudanças |
| Latência HTTP · coleta atual | p95 interno D-1 acima de 1 s ou aproximação sustentada do orçamento de 1,5 s | 10 min | Alta | Comparar HTTP externo com timer interno, inspecionar conexões e SQL |
| Perdas · sonda sintética proposta | Acima de 5% de requisições planejadas, incluindo timeout de 2 s, falhas e ausências, sem dupla contagem | 5 min | Crítica | Verificar DNS, proxy, aplicação e banco, reproduzir o cenário |
| Saturação · JVM atual, pool/IOPS propostos | CPU/heap acima de 80%, pool sem folga ou fila de I/O crescente | 15 min | Alta | Revisar GC, pool e contenção antes de escalar |
| Consolidações pendentes · medição proposta | Dia elegível ainda pendente 15 min após a virada ou fila em crescimento persistente | 15 min | Alta | Verificar scheduler, acesso ao Lançamentos e ordem de execução |
| Divergência financeira · registro persistido, alerta proposto | Primeiro registro de divergência ou bloqueio ativo | Imediata | Crítica | Suspender reprocessamento manual, investigar e obter aprovação operacional |
| Falhas de integração · logs existentes, contador proposto | Tentativas esgotadas em dois ciclos consecutivos ou falha persistente de escopo M2M | 2 ciclos | Alta | Revisar conectividade, timeouts, credenciais e permissões |
| Backup · produção | Último backup diário ausente ou PITR fora do intervalo esperado | 24 h ou 15 min para PITR | Crítica | Restaurar cobertura, verificar integridade e ensaiar recuperação |
