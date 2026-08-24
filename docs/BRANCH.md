# demo/01-cacheable-happy-path

Акт 2: Redis помогает

Проблема: Прогретый Redis снижает задержку и частоту обращений к БД.

Сценарий по умолчанию: `01-cacheable-happy-path`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/01-cacheable-happy-path`

k6:
- `load/k6/01-cacheable-happy-path.js`

Команды Makefile:
- `make talk-up`
- `make demo-01`

Grafana:
- 02 До и после: без кэша и с Redis

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-01` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Прогретый Redis снижает задержку и частоту обращений к БД.
