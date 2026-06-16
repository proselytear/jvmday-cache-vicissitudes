# postgres_exporter

The compose stack uses `quay.io/prometheuscommunity/postgres-exporter:v0.17.1` with:

```text
DATA_SOURCE_NAME=postgresql://cachelab:cachelab@postgres:5432/cachelab?sslmode=disable
```

Alloy scrapes `postgres-exporter:9187`.

