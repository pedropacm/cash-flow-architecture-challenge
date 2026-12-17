# Cash Flow Management

Registre créditos e débitos, encerre dias financeiros e consulte saldos diários e por período. O Angular usa um proxy Nginx de mesma origem para acessar dois serviços independentes em Java 21 e Spring Boot. Lançamentos possui os movimentos, o calendário financeiro e a autenticação. Consolidado processa dias encerrados em ordem, por REST autenticado, e consulta exclusivamente seu banco de saldos. O Docker Compose usa duas bases em uma instância PostgreSQL.

## Quick start

Use Linux ou WSL com Bash, Git, Docker com Compose, OpenSSL, curl, jq, Python 3 com `bcrypt` e dados de fuso horário. Confira se `docker version` consegue acessar o daemon. Java 21 e Node.js 24 com npm são necessários para builds e testes executados no host.

```sh
git clone https://github.com/pedropacm/cash-flow-architecture-challenge.git
cd cash-flow-architecture-challenge
# If reviewing an unmerged increment, check out the supplied revision before running setup.
python3 -m venv .venv
. .venv/bin/activate
python3 -m pip install bcrypt==5.0.0
bash scripts/setup-local.sh --demo
```

Se `import bcrypt` já funcionar, pule o ambiente virtual e a instalação do pacote. O [script de setup](scripts/setup-local.sh) cria o arquivo ignorado `.env.demo` com credenciais locais para banco, serviço e usuários demonstrativos. Ele gera um hash BCrypt para a identidade M2M e chaves RSA de 2048 bits em `secrets/demo/`. Lançamentos recebe a chave privada e Consolidado recebe a pública. A demonstração começa no dia anterior em `America/Sao_Paulo`. O setup preserva configurações e chaves existentes e recusa regenerar credenciais se o volume do projeto já existir.

### Demonstrate entries and consolidation now

Inicie Lançamentos primeiro para inserir os dados históricos antes do scheduler. A demonstração usa o projeto Compose `cashflow-demo`, com portas e armazenamento separados.

```sh
docker compose --env-file .env.demo -p cashflow-demo up --build --detach entries frontend
curl --fail --silent --show-error --retry 25 --retry-delay 2 --retry-all-errors --max-time 5 \
  http://127.0.0.1:18081/actuator/health
bash scripts/provision-demo-users.sh --demo
docker compose --env-file .env.demo -p cashflow-demo up --build --detach consolidation
```

1. Abra o [frontend demonstrativo](http://127.0.0.1:18080). Consulte as senhas em `.env.demo` no editor local. Mantenha o arquivo privado.
2. Entre como `funcionario` com `DEMO_EMPLOYEE_PASSWORD`. Registre um **Crédito** ou **Débito** para hoje. Digite um valor positivo. A natureza selecionada determina o sinal.
3. Saia e entre como `contador` ou `gestor` com `DEMO_ACCOUNTANT_PASSWORD` ou `DEMO_MANAGER_PASSWORD`. Em **Relatórios**, selecione **Consultar D-1**. Após a recuperação automática, espere R$ 125,50 em créditos, −R$ 25,25 em débitos e saldo de R$ 100,25.
4. Consulte o período entre a data inicial em `.env.demo` e hoje. O relatório mostra o saldo existente e indica dias sem consolidação. Ao reabrir a demonstração depois, inclua no período a data original do dado semeado.

A carga inicial roda apenas no comando de demonstração, gravando movimentos imutáveis de um dia passado no banco isolado. O scheduler regular fecha o dia, consulta os movimentos por M2M e persiste o saldo. O lançamento feito hoje segue as regras normais.

Para parar a demonstração preservando os dados:

```sh
docker compose --env-file .env.demo -p cashflow-demo down
```

### Local workspace without historical fixtures

Execute `bash scripts/setup-local.sh` para criar `.env` e as chaves em `secrets/`. A data inicial padrão é hoje. Em um ambiente existente, preserve o calendário e as credenciais originais. PostgreSQL inicializa somente um volume novo. Se o volume antecede a criação da conta de execução, veja o [provisionamento de Lançamentos](docs/05-implementation/financial-entries.md#local-provisioning).

```sh
docker compose up --build --detach
curl --fail --silent --show-error --retry 25 --retry-delay 2 --retry-all-errors --max-time 5 \
  http://127.0.0.1:8081/actuator/health
bash scripts/provision-demo-users.sh
```

O frontend local usa http://127.0.0.1:8080. O script de contas lê as senhas geradas pelo setup ou solicita seu preenchimento sem exibi-las. Contas existentes são preservadas.

| Interface | Normal ports | Demo ports |
|---|---|---|
| Angular | [8080](http://127.0.0.1:8080) | [18080](http://127.0.0.1:18080) |
| Entries Swagger UI | [8081](http://127.0.0.1:8081/swagger-ui.html) | [18081](http://127.0.0.1:18081/swagger-ui.html) |
| Consolidation Swagger UI | [8082](http://127.0.0.1:8082/swagger-ui.html) | [18082](http://127.0.0.1:18082/swagger-ui.html) |

Os dois backends publicam OpenAPI em `/v3/api-docs`. O Nginx encaminha somente as rotas públicas de negócio. Consulte os contratos de [Lançamentos](docs/05-implementation/financial-entries.md#api-behavior) e [Consolidado](docs/05-implementation/consolidation.md#reports).

## Tests

Execute o Maven Wrapper com Docker disponível para Testcontainers. O frontend usa Node.js 24 e npm.

```sh
(cd backend && ./mvnw -B -ntp verify)
npm --prefix frontend ci
npm --prefix frontend test
npm --prefix frontend run build
```

Execute o smoke test integrado no mesmo dia em que criar uma demonstração descartável. Rode primeiro `npm --prefix frontend ci` no host para importar as dependências do frontend. O teste grava lançamentos de exemplo.

```sh
COMPOSE_ENV_FILES=.env.demo ENTRIES_PORT=18081 CONSOLIDATION_PORT=18082 FRONTEND_PORT=18080 \
  bash tests/smoke/bootstrap.sh
SMOKE_EXPECT_DEMO_HISTORY=1 node --env-file=.env.demo frontend/tests/integration-smoke.mjs
```

O [workflow](.github/workflows/bootstrap.yml) executa builds, testes, smoke isolado e gates de segurança, com publicação de relatórios. O smoke de infraestrutura verifica o binário fixado do k6 2.4.0. Para executar carga e cenário de indisponibilidade, veja o [relatório M9](docs/06-validation/quality-and-performance.md) e a [matriz](docs/02-requirements/traceability-matrix.md).

As verificações do M12 foram locais. Posteriormente, o pipeline hospedado do commit `f967d3f` foi executado com sucesso. [Execução no GitHub Actions](https://github.com/pedropacm/cash-flow-architecture-challenge/actions/runs/49961551291).

## Monitoring and security

O perfil opcional Prometheus/Grafana, o diagnóstico e as políticas de API estão na [operação](docs/07-operations-and-security/devsecops-and-observability.md). As rotas de monitoramento ficam fora do proxy.

O comando `bash scripts/security-review.sh dependencies` usa o gate estrito. A demonstração no CI usa `bash scripts/security-review.sh dependencies-demo` e reconhece apenas as 23 exceções exatas do [ADR-015](docs/08-architecture-governance/decisions/015-temporary-local-demo-vulnerability-acceptance.md), até 15/01/2027 às 22h05 BRT. O Trivy preserva as severidades originais. Novos achados HIGH/CRITICAL, falhas de scanner, lacunas de inventário e exceções expiradas ou incompatíveis bloqueiam o gate. **A implantação desta versão em produção é proibida.**

## Architecture and limits

- [Avaliação final e roteiro de 5 minutos](docs/09-final-assessment/architecture-assessment.md).
- [Índice da documentação](docs/README.md), [diagramas e fluxos da implementação](docs/03-target-architecture/diagrams/current-system.md) e [decisões](docs/08-architecture-governance/decisions/README.md).
- [Proposta de produção](docs/03-target-architecture/deployment-architecture.md) e [custos AWS e Google Cloud](docs/04-delivery-planning/cost-estimation.md).
- A demonstração usa uma instância PostgreSQL e um scheduler. Capacidade sob escrita sustentada e failover permanecem fora da validação. A avaliação registra os limites e as opções futuras.

## Author

Pedro Melo
