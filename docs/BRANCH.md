# main

`main` содержит итоговый код, инфраструктуру, k6-сценарии, дашборды и документацию.

Сценарий по умолчанию: `final-reference`.

Основные команды:

```sh
make verify
make talk-up
make smoke
make demo-performance
make demo-db-degradation
make demo-metrics
```

Основные HTTP-точки:

- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/{scenario}`

Итоговые дашборды:

- `11 Метрики и отказные тесты`
- `13 Скрытая деградация БД`

Ключевой тезис: для каждой области кэша отдельно определяются свежесть, ключ, инвалидация, поведение при отказе, совместимость релизов и наблюдаемость.
