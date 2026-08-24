# demo/04-stale-data-fixed

Акт 3: простое исправление

Проблема: Инвалидация после изменения устраняет немедленное чтение устаревших данных в этом сервисе.

Сценарий по умолчанию: `04-stale-data-fixed`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/04-stale-data-fixed`

k6:
- `load/k6/04-stale-data-fixed.js`

Команды Makefile:
- `make talk-up`
- `make demo-04`

Grafana:
- 03 Корректность: устаревшие данные

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-04` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Инвалидация после изменения устраняет немедленное чтение устаревших данных в этом сервисе.
