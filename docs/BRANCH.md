# demo/05-cache-aside-failure

Акт 3: сбой инвалидации

Проблема: Изменение в БД проходит, а очистка кэша завершается ошибкой. В кэше остаются устаревшие данные.

Сценарий по умолчанию: `05-cache-aside-failure`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/05-cache-aside-failure`

k6:
- `load/k6/05-cache-aside-failure.js`

Команды Makefile:
- `make talk-up`
- `make demo-05`

Grafana:
- 04 Ошибки инвалидации

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-05` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Изменение в БД проходит, а очистка кэша завершается ошибкой. В кэше остаются устаревшие данные.
