# demo/10-cache-stampede-protected

Акт 4: single-flight

Проблема: Single-flight и случайный разброс TTL уменьшают число одновременных загрузок.

Сценарий по умолчанию: `10-cache-stampede-protected`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/10-cache-stampede-protected`

k6:
- `load/k6/10-cache-stampede-protected.js`

Команды Makefile:
- `make talk-up`
- `make demo-10`

Grafana:
- 05 Лавина запросов

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-10` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Single-flight и случайный разброс TTL уменьшают число одновременных загрузок.
