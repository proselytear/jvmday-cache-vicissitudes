# demo/11-local-cache-caffeine-bug

Акт 6: расхождение локальных кэшей

Проблема: Локальный кэш Caffeine в app-a остается устаревшим после инвалидации Redis через app-b.

Сценарий по умолчанию: `11-local-cache-caffeine-bug`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/11-local-cache-caffeine-bug`

k6:
- `load/k6/11-local-cache-two-pods.js`

Команды Makefile:
- `make talk-up`
- `make demo-11`

Grafana:
- 08 Локальный кэш и Redis

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-11` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Локальный кэш Caffeine в app-a остается устаревшим после инвалидации Redis через app-b.
