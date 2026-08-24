# Наблюдаемость

Поток данных:

```text
Spring Boot -> /actuator/prometheus -> Alloy -> Mimir
Spring Boot -> JSON-файлы журналов -> Alloy -> Loki
Spring Boot -> OTLP-трассировки -> Alloy -> Tempo
redis_exporter ---------------------> Alloy -> Mimir
postgres_exporter ------------------> Alloy -> Mimir
Grafana -> Mimir, Loki, Tempo
```

Alloy опрашивает цели каждые 5 секунд. В одноэкземплярном режиме доступен `app`; в сценическом режиме доступны `app-a` и `app-b`. Недоступные цели из другой топологии не участвуют в запросах.

| Сервис | Порт хоста | Переменная |
| --- | --- | --- |
| app | 8080 | `HOST_APP_PORT` |
| app-a | 8081 | `HOST_APP_A_PORT` |
| app-b | 8082 | `HOST_APP_B_PORT` |
| PostgreSQL | 5432 | `HOST_POSTGRES_PORT` |
| Redis | 6379 | `HOST_REDIS_PORT` |
| Grafana | 3000 | `HOST_GRAFANA_PORT` |
| Mimir | 9009 | `HOST_MIMIR_PORT` |
| Loki | 3100 | `HOST_LOKI_PORT` |
| Tempo | 3200 | `HOST_TEMPO_PORT` |
| Alloy | 12345 | `HOST_ALLOY_PORT` |
| OTLP gRPC | 4317 | `HOST_OTLP_GRPC_PORT` |
| OTLP HTTP | 4318 | `HOST_OTLP_HTTP_PORT` |

Все порты привязаны к `127.0.0.1`. Изменение `HOST_*` влияет только на доступ с хоста. Внутри Docker остаются адреса `mimir:9009`, `loki:3100`, `tempo:3200` и `alloy:4318`.

## Поиск трассировки из журнала

1. Откройте Explore в Grafana.
2. Выберите Loki и выполните `{job="cache-vicissitudes-lab"} | json`.
3. Возьмите `traceId` из нужной строки.
4. Переключитесь на Tempo и найдите трассировку по этому идентификатору.

Дашборды загружаются из `infrastructure/grafana/dashboards`, источники данных из `infrastructure/grafana/provisioning`. `make verify-static` проверяет JSON, уникальность UID и обе схемы Compose.
