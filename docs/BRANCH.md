# demo/08-cache-key-safe-cardinality-tradeoff

Акт 3: безопасная граница авторизации

Проблема: Проверка доступа выполняется до обращения к кэшу, поэтому пользователь без прав получает 403.

Сценарий по умолчанию: `08-cache-key-safe-cardinality-tradeoff`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/08-cache-key-safe-cardinality-tradeoff`

k6:
- `load/k6/08-cache-key-safe.js`

Команды Makefile:
- `make talk-up`
- `make demo-08`

Grafana:
- 07 Безопасность ключа кэша

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-08` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Проверка доступа выполняется до обращения к кэшу, поэтому пользователь без прав получает 403.
