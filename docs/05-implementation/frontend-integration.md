# Frontend and integration

O Angular oferece login, logout, crédito, débito e relatórios D-1 e por período. Funcionários criam lançamentos, contadores criam e consultam relatórios, e gestores consultam relatórios. O navegador mantém JWT apenas em memória. A autorização do servidor é determinante.

Os valores permanecem como texto decimal na interface. `lossless-json` preserva os tokens numéricos do JSON na escrita e na leitura. Para repetir um envio ainda não confirmado, a mesma chave de idempotência é mantida para o mesmo usuário e conteúdo durante a sessão da página. Ao recarregá-la, a sessão e a chave pendente são descartadas.

O Nginx serve a aplicação e encaminha somente as rotas públicas de login, lançamento e relatório na mesma origem. Rotas M2M ficam fora do proxy. Uma falha de Lançamentos não impede o proxy de servir os recursos estáticos ou encaminhar consultas autenticadas ao Consolidado.

Consulte o [Quick Start](../../README.md#quick-start) e os [comandos de teste](../../README.md#tests).

## Validation record

No M8.5, o build e os cinco testes unitários passaram. O Compose descartável provisionou os três perfis, preservou as contas ao repetir o setup e passou no smoke autenticado via Nginx. D-1 permaneceu disponível com Lançamentos parado. O ambiente temporário foi removido. GitHub Actions hospedado e navegação manual ficaram fora da execução.
