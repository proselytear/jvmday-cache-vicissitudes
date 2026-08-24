# demo/06-negative-caching-bug

Акт 3: негативное кэширование

Проблема: Сохраненный маркер NOT_FOUND переживает создание товара и приводит к ложному ответу 404.

Сценарий по умолчанию: `06-negative-caching-bug`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/06-negative-caching-bug`

k6:
- `load/k6/06-negative-caching.js`

Команды Makefile:
- `make talk-up`
- `make demo-06`

Grafana:
- 06 Негативное кэширование

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-06` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Сохраненный маркер NOT_FOUND переживает создание товара и приводит к ложному ответу 404.
