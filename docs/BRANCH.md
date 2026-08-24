# demo/07-cache-key-security-bug

Акт 3: обход авторизации

Проблема: Ключ не учитывает контекст доступа, поэтому другой пользователь получает ранее сохраненный DTO.

Сценарий по умолчанию: `07-cache-key-security-bug`

Основные HTTP-точки:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/07-cache-key-security-bug`

k6:
- `load/k6/07-cache-key-security-bug.js`

Команды Makefile:
- `make talk-up`
- `make demo-07`

Grafana:
- 07 Безопасность ключа кэша

Метрики для проверки:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `hikaricp_connections_pending`
- `cache_demo_cache_loader_invocations_total`
- счетчики конкретного сценария из `docs/METRICS.md`

Проверка:
Запустите `make demo-07` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
Ключ не учитывает контекст доступа, поэтому другой пользователь получает ранее сохраненный DTO.
