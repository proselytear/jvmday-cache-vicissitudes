# demo/03-stale-data-bug

Акт 3: устаревшие данные

Проблема: После изменения товара Redis не очищается, поэтому версия в кэше отстает от версии в БД.

Сценарий по умолчанию: `03-stale-data-bug`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/03-stale-data-bug`

k6:
- `load/k6/03-stale-data-bug.js`

Команды Makefile:
- `make talk-up`
- `make demo-03`

Grafana:
- 03 Корректность: устаревшие данные

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-03` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
После изменения товара Redis не очищается, поэтому версия в кэше отстает от версии в БД.
