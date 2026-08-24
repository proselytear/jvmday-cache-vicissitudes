# demo/00-baseline-no-cache

Акт 1: исходная система без кэша

Проблема: Каждое чтение доходит до PostgreSQL, поэтому под нагрузкой растут p95/p99 и ожидание соединений Hikari.

Сценарий по умолчанию: `00-baseline-no-cache`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/00-baseline-no-cache`

k6:
- `load/k6/00-baseline-no-cache.js`

Команды Makefile:
- `make talk-up`
- `make demo-00`

Grafana:
- 02 До и после: без кэша и с Redis

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-00` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Каждое чтение доходит до PostgreSQL, поэтому под нагрузкой растут p95/p99 и ожидание соединений Hikari.
