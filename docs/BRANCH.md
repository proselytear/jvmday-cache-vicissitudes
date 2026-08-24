# demo/12-serialization-release-bug

Акт 5: совместимость релизов

Проблема: Старый объект в кэше вызывает ошибку десериализации, резервную загрузку из БД и восстановление записи.

Сценарий по умолчанию: `12-serialization-release-bug`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/12-serialization-release-bug`

k6:
- `load/k6/12-serialization-release-bug.js`

Команды Makefile:
- `make talk-up`
- `make demo-12`

Grafana:
- 09 Сериализация и релиз

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-12` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Старый объект в кэше вызывает ошибку десериализации, резервную загрузку из БД и восстановление записи.
