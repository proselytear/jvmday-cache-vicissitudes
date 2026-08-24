#!/usr/bin/env sh
set -eu

SCENARIO="${1:?требуется имя сценария}"
SCRIPT="${2:?требуется путь к сценарию k6}"
DASHBOARD="${3:?требуется название дашборда}"
BASE_URL="${BASE_URL:-http://localhost:8080}"
K6_BASE_URL="${K6_BASE_URL:-http://app:8080}"
HOST_GRAFANA_PORT="${HOST_GRAFANA_PORT:-3000}"
PRODUCT_ID="${PRODUCT_ID:-00000000-0000-0000-0000-000000000001}"
ACCOUNT_ID="${ACCOUNT_ID:-11111111-1111-1111-1111-111111111111}"
HOST_APP_B_URL="${HOST_APP_B_URL:-}"
HEALTH_RETRIES="${HEALTH_RETRIES:-60}"
HEALTH_SLEEP_SECONDS="${HEALTH_SLEEP_SECONDS:-2}"
export K6_BASE_URL

printf "Проверка готовности приложения...\n"
attempt=1
until curl -fs "$BASE_URL/actuator/health" >/dev/null 2>&1; do
  if [ "$attempt" -ge "$HEALTH_RETRIES" ]; then
    printf "Приложение не стало доступно после %s попыток: %s\n" "$HEALTH_RETRIES" "$BASE_URL/actuator/health" >&2
    exit 1
  fi
  sleep "$HEALTH_SLEEP_SECONDS"
  attempt=$((attempt + 1))
done

printf "Сброс и настройка сценария %s...\n" "$SCENARIO"
curl -fsS -X POST "$BASE_URL/api/admin/demo/reset" >/dev/null
curl -fsS -X POST "$BASE_URL/api/admin/demo/scenario/$SCENARIO" >/dev/null
if [ -n "$HOST_APP_B_URL" ]; then
  curl -fsS -X POST "$HOST_APP_B_URL/api/admin/demo/reset" >/dev/null
  curl -fsS -X POST "$HOST_APP_B_URL/api/admin/demo/scenario/$SCENARIO" >/dev/null
fi

printf "Запуск k6: %s\n" "$SCRIPT"
scripts/run-k6.sh "$SCRIPT"

cat <<EOF

Ссылки:
  Приложение: $BASE_URL
  Grafana:    http://localhost:$HOST_GRAFANA_PORT/dashboards
  Дашборд:    $DASHBOARD

Ожидаемые метрики:
  http_server_requests_seconds_bucket
  hikaricp_connections_active / hikaricp_connections_pending
  cache_demo_cache_loader_invocations_total
  cache_demo_stale_reads_total / cache_demo_auth_mismatch_total / cache_demo_redis_outage_fallback_total по сценарию
  redis_commands_processed_total
  pg_stat_database_xact_commit

Ручные проверки:
  curl -fsS $BASE_URL/api/admin/demo/state
  curl -fsS $BASE_URL/api/products/$PRODUCT_ID/card
  curl -fsS -H 'X-User-Id: user-a' -H 'X-Tenant-Id: tenant-1' -H 'X-Role: MANAGER' $BASE_URL/api/accounts/$ACCOUNT_ID
EOF
