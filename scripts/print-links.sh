#!/usr/bin/env sh
set -eu

HOST_APP_PORT="${HOST_APP_PORT:-8080}"
HOST_APP_A_PORT="${HOST_APP_A_PORT:-8081}"
HOST_APP_B_PORT="${HOST_APP_B_PORT:-8082}"
HOST_GRAFANA_PORT="${HOST_GRAFANA_PORT:-3000}"
HOST_MIMIR_PORT="${HOST_MIMIR_PORT:-9009}"
HOST_LOKI_PORT="${HOST_LOKI_PORT:-3100}"
HOST_TEMPO_PORT="${HOST_TEMPO_PORT:-3200}"
HOST_ALLOY_PORT="${HOST_ALLOY_PORT:-12345}"
GRAFANA_ADMIN_USER="${GRAFANA_ADMIN_USER:-admin}"
GRAFANA_ADMIN_PASSWORD="${GRAFANA_ADMIN_PASSWORD:-admin}"

cat <<EOF
Приложение (make up): http://localhost:$HOST_APP_PORT
Приложение A:         http://localhost:$HOST_APP_A_PORT
Приложение B:         http://localhost:$HOST_APP_B_PORT
Проверка A:           http://localhost:$HOST_APP_A_PORT/actuator/health
Метрики A:            http://localhost:$HOST_APP_A_PORT/actuator/prometheus
Grafana:               http://localhost:$HOST_GRAFANA_PORT  $GRAFANA_ADMIN_USER / $GRAFANA_ADMIN_PASSWORD
Акт 1:                http://localhost:$HOST_GRAFANA_PORT/d/cache-honest-db-bottleneck/honest-db-bottleneck
До и после:           http://localhost:$HOST_GRAFANA_PORT/d/cache-baseline-redis/before-after
Инвалидация:          http://localhost:$HOST_GRAFANA_PORT/d/cache-invalidation-failures/invalidation
Лавина:               http://localhost:$HOST_GRAFANA_PORT/d/cache-stampede/stampede
Отказ Redis:          http://localhost:$HOST_GRAFANA_PORT/d/cache-cold-outage/cold-cache-outage
Скрытая деградация:   http://localhost:$HOST_GRAFANA_PORT/d/cache-hidden-db-degradation/hidden-db-degradation
Итоговый экран:       http://localhost:$HOST_GRAFANA_PORT/d/cache-final-reference/final-reference
Mimir:                 http://localhost:$HOST_MIMIR_PORT
Loki:                  http://localhost:$HOST_LOKI_PORT
Tempo:                 http://localhost:$HOST_TEMPO_PORT
Alloy:                 http://localhost:$HOST_ALLOY_PORT
EOF
