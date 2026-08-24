# redis_exporter

Compose запускает `oliver006/redis_exporter:v1.70.0` с адресом Redis внутри сети контейнеров:

```text
REDIS_ADDR=redis://redis:6379
```

Alloy опрашивает `redis-exporter:9121`.
