# Financial entries service

Lançamentos possui os movimentos, o estado dos dias financeiros e as contas de usuários. Aceita lançamentos mesmo se Consolidado estiver indisponível.

## Local provisioning

Em um ambiente novo, use o [setup automatizado](../../README.md#quick-start). Para provisionamento manual, configure as variáveis de `.env.example` com credenciais próprias e mantenha as chaves fora do Git. Os caminhos padrão ficam sob `secrets/`. Gere chaves somente no provisionamento inicial.

```sh
umask 077
mkdir -p secrets
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out secrets/entries-jwt-private.pem
openssl pkey -in secrets/entries-jwt-private.pem -pubout -out secrets/entries-jwt-public.pem
```

Em `.env`, configure `ENTRIES_CONTAINER_USER` se o UID e GID sem privilégios forem diferentes de `1000:1000`. Use o hash BCrypt de `consolidation` em `ENTRIES_SERVICE_PASSWORD_HASH`. Delimite o hash com aspas simples para que o Compose preserve os cifrões. Use segredo distinto por ambiente. Para gerar manualmente o hash, é possível usar `htpasswd -nBC 12 consolidation` e copiar a parte após os dois-pontos, ou usar Python com `bcrypt` e entrada via `getpass.getpass()`.

Para atualizar um volume que antecede o papel de execução, inicie PostgreSQL com as novas variáveis e rode o script de criação do papel antes de Lançamentos. O procedimento preserva os bancos e concede acesso ao papel de execução.

```sh
docker compose up --detach postgres
docker compose exec -T postgres psql -U postgres -v ON_ERROR_STOP=1 \
  -f /docker-entrypoint-initdb.d/02-create-entries-runtime-role.sql
docker compose up --build --detach entries
```

Provisione usuários iniciais, se necessário, com o proprietário do banco e após o Flyway. Informe UUID, nome, e-mail, login, hash BCrypt e um dos valores internos `EMPLOYEE`, `ACCOUNTANT` ou `MANAGER`, em sessão SQL privada e parametrizada. O CRUD não é exposto.

## API behavior

Swagger UI fica em `/swagger-ui.html` e OpenAPI em `/v3/api-docs`.

- `POST /api/v1/user/login` recebe `login` e `password`. Retorna `accessToken`, `tokenType` e `expiresIn`. A audiência é `cash-flow-api`, com perfil `FUNCIONARIO`, `CONTADOR` ou `GESTOR`.
- `POST /api/v1/financial-entry` exige JWT de usuário e `Idempotency-Key`. Recebe `date`, `value`, `nature` (`CREDITO` ou `DEBITO`) e `description`. Responde 201 com `Location`. Repetir o conteúdo com a mesma chave devolve o mesmo registro, inclusive após fechamento. Conteúdo divergente retorna 409. Envie os números decimais sem conversão em ponto flutuante binário.
- `GET /api/v1/financial-entry/{id}` retorna o lançamento pertencente ao funcionário ou contador autenticado.
- `POST /internal/v1/auth/token` recebe a credencial de serviço via Basic e emite JWT RS256 com audiência `cash-flow-entries` e escopos `financial-days:close` e `financial-entries:read-closed`. Em produção, requer HTTPS e segmentação privada.
- `PUT /internal/v1/financial-days/{date}/closure` exige escopo de fechamento. Um dia passado sem movimento também é encerrável. Repetir a chamada preserva a hora original do fechamento.
- `GET /api/v1/financial-entries/{date}` exige escopo de leitura de dia fechado. Retorna o conjunto de lançamentos, inclusive vazio, ou 409 para dia aberto.

Configure `FINANCIAL_START_DATE` e `FINANCIAL_ZONE` em comum com o [Consolidado](consolidation.md). O serviço recusa iniciar com configuração que omita movimento registrado ou difira do calendário persistido. O papel de execução lê e insere lançamentos. Flyway usa outro papel. Os valores usam `numeric` e `BigDecimal`. Criação usa lock compartilhado e fechamento usa lock exclusivo sobre a mesma data, em transações PostgreSQL com timeout de lock de 1 s por padrão.

## Verify

```sh
(cd backend && ./mvnw -B -ntp -pl entries -am verify)
```

Os testes usam Docker, um PostgreSQL descartável e credenciais e chaves sintéticas.

Na entrega do M8.3 passaram 8 testes unitários e 11 de integração. Cobertura: persistência decimal exata, identidade e horário definidos pelo servidor, replay concorrente, permissões que preservam imutabilidade, fechamento, contenção, JWT, escopos e OpenAPI. CI hospedado ficou fora da verificação.

O smoke de infraestrutura passou com Compose novo, chaves temporárias e papéis separados para migração e execução. O projeto e o volume descartável foram removidos.
