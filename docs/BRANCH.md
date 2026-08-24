# demo/14-redis-outage

Акт 4: отказ Redis

Проблема: Режим fail-open ухудшает задержку, а fail-closed возвращает 503.

Сценарий по умолчанию: `14-redis-outage`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/14-redis-outage`

k6:
- `load/k6/14-redis-outage.js`

Команды Makefile:
- `make talk-up`
- `make demo-14`

Grafana:
- 10 Холодный кэш и отказ Redis

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-14` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Режим fail-open ухудшает задержку, а fail-closed возвращает 503.
