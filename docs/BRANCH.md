# demo/15-final-reference

Акт 8: итоговая реализация

Проблема: Явные TTL, наблюдаемость, ограниченная резервная загрузка, версии префиксов и тесты образуют проверяемую итоговую конфигурацию лаборатории.

Сценарий по умолчанию: `15-final-reference`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/15-final-reference`

k6:
- `load/k6/final-reference-smoke.js`

Команды Makefile:
- `make talk-up`
- `make demo-15`

Grafana:
- 11 Итоговый дашборд

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-15` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Явные TTL, наблюдаемость, ограниченная резервная загрузка, версии префиксов и тесты образуют проверяемую итоговую конфигурацию лаборатории.
