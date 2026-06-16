# Observability

Data path:

```text
Spring Boot app
  -> /actuator/prometheus
  -> JSON logs in /var/log/cache-lab/*.log
  -> OTLP traces to Alloy

Alloy
  -> scrapes app, app-a, app-b, redis_exporter, postgres_exporter
  -> remote_write to Mimir
  -> reads JSON logs and writes to Loki
  -> receives OTLP traces and exports to Tempo

Grafana
  -> Mimir datasource for metrics
  -> Loki datasource for logs
  -> Tempo datasource for traces
```

Important ports:

| Service | Port |
| --- | --- |
| app | 8080 |
| app-a | 8081 |
| app-b | 8082 |
| PostgreSQL | 5432 |
| Redis | 6379 |
| Grafana | 3000 |
| Mimir | 9009 |
| Loki | 3100 |
| Tempo | 3200 |
| Alloy | 12345 |
| OTLP gRPC | 4317 |
| OTLP HTTP | 4318 |

Trace lookup:

1. Open Grafana Explore.
2. Select Loki.
3. Query `{job="cache-vicissitudes-lab"} | json`.
4. Copy a `traceId` from a log line.
5. Switch to Tempo and search by trace id.

