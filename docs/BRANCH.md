# demo/13-cold-cache-db-collapse

Акты 4 и 7: холодный кэш

Проблема: Очистка Redis возвращает поток чтения в PostgreSQL.

Сценарий по умолчанию: `13-cold-cache-db-collapse`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/13-cold-cache-db-collapse`

k6:
- `load/k6/13-cold-cache-db-collapse.js`

Команды Makefile:
- `make talk-up`
- `make demo-13`

Grafana:
- 10 Холодный кэш и отказ Redis

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-13` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Очистка Redis возвращает поток чтения в PostgreSQL.
