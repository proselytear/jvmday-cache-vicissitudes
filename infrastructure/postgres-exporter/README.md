# postgres_exporter

Compose запускает `quay.io/prometheuscommunity/postgres-exporter:v0.17.1`. Параметры подключения берутся из тех же переменных PostgreSQL, что и у приложения:

```text
DATA_SOURCE_URI=postgres:5432/${POSTGRES_DB}?sslmode=disable
DATA_SOURCE_USER=${POSTGRES_USER}
DATA_SOURCE_PASS=${POSTGRES_PASSWORD}
```

Alloy опрашивает `postgres-exporter:9187`.
