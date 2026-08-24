# demo/02-warm-vs-cold-cache

Акт 2: прогретый и холодный кэш

Проблема: Холодный кэш оплачивает загрузку из БД, а прогретый скрывает эту стоимость.

Сценарий по умолчанию: `02-warm-vs-cold-cache`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/02-warm-vs-cold-cache`

k6:
- `load/k6/02-warm-vs-cold-cache.js`

Команды Makefile:
- `make talk-up`
- `make demo-02`

Grafana:
- 02 До и после: без кэша и с Redis

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-02` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Холодный кэш оплачивает загрузку из БД, а прогретый скрывает эту стоимость.
