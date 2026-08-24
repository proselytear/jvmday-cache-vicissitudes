# demo/09-cache-stampede-bug

Акт 4: одновременное истечение TTL

Проблема: Истечение TTL популярного ключа вызывает множество загрузок и рост давления на БД.

Сценарий по умолчанию: `09-cache-stampede-bug`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/09-cache-stampede-bug`

k6:
- `load/k6/09-cache-stampede-bug.js`

Команды Makefile:
- `make talk-up`
- `make demo-09`

Grafana:
- 05 Лавина запросов

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-09` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Истечение TTL популярного ключа вызывает множество загрузок и рост давления на БД.
