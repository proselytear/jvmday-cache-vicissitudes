#!/usr/bin/env sh
set -eu

BASE_URL="${BASE_URL:-http://localhost:${HOST_APP_PORT:-8080}}"
SECONDARY_BASE_URL=""
PRODUCT_ID="${PRODUCT_ID:-00000000-0000-0000-0000-000000000001}"
ACCOUNT_ID="${ACCOUNT_ID:-11111111-1111-1111-1111-111111111111}"

command -v jq >/dev/null 2>&1 || {
  printf "Для проверки дашбордов требуется jq.\n" >&2
  exit 1
}

if ! curl -fsS --max-time 2 "$BASE_URL/actuator/health" >/dev/null 2>&1; then
  two_pod_url="http://localhost:${HOST_APP_A_PORT:-8081}"
  if curl -fsS --max-time 2 "$two_pod_url/actuator/health" >/dev/null 2>&1; then
    BASE_URL="$two_pod_url"
    SECONDARY_BASE_URL="http://localhost:${HOST_APP_B_PORT:-8082}"
  fi
fi

printf "Проверяется приложение: %s\n" "$BASE_URL"

curl -fsS "$BASE_URL/actuator/health"
printf "\n"
curl -fsS "$BASE_URL/actuator/prometheus" | grep -E "http_server_requests|cache_demo" >/dev/null
curl -fsS "$BASE_URL/api/admin/demo/version" >/dev/null
curl -fsS "$BASE_URL/api/admin/demo/outbox" >/dev/null
curl -fsS "$BASE_URL/api/admin/demo/cache-repairs" >/dev/null
curl -fsS "$BASE_URL/api/admin/demo/check-local-stale/$PRODUCT_ID" >/dev/null
curl -fsS "$BASE_URL/api/products/$PRODUCT_ID/card" >/dev/null
curl -fsS -H "X-User-Id: user-a" -H "X-Tenant-Id: tenant-1" -H "X-Role: MANAGER" "$BASE_URL/api/accounts/$ACCOUNT_ID" >/dev/null

if [ -n "$SECONDARY_BASE_URL" ]; then
  printf "Проверяется второе приложение: %s\n" "$SECONDARY_BASE_URL"
  curl -fsS "$SECONDARY_BASE_URL/actuator/health" >/dev/null
  primary_scenario="$(curl -fsS "$BASE_URL/api/admin/demo/state" | jq -r '.scenario')"
  secondary_scenario="$(curl -fsS "$SECONDARY_BASE_URL/api/admin/demo/state" | jq -r '.scenario')"
  test "$primary_scenario" = "$secondary_scenario"
  curl -fsS "$SECONDARY_BASE_URL/api/products/$PRODUCT_ID/card" >/dev/null
fi

unknown_scenario_status="$(curl -sS -o /dev/null -w '%{http_code}' -X POST "$BASE_URL/api/admin/demo/scenario/unknown")"
test "$unknown_scenario_status" = "400"

test -f infrastructure/grafana/provisioning/datasources/datasources.yml
test -f infrastructure/grafana/provisioning/dashboards/dashboards.yml
test -f infrastructure/mimir/mimir.yml
test -f infrastructure/alloy/config.alloy
test -f infrastructure/loki/loki.yml
test -f docs/CACHE_CONTRACT.md

for dashboard in \
  00-honest-db-bottleneck.json \
  01-cache-lab-overview.json \
  02-baseline-vs-redis.json \
  03-correctness-stale-data.json \
  04-invalidation-failures.json \
  05-cache-stampede.json \
  06-negative-caching.json \
  07-cache-key-security.json \
  08-local-cache-redis.json \
  09-serialization-release.json \
  10-cold-cache-redis-outage.json \
  11-final-reference.json \
  11-traces-and-logs.json \
  13-hidden-db-degradation.json
do
  dashboard_path="infrastructure/grafana/dashboards/$dashboard"
  test -f "$dashboard_path"
  jq -e . "$dashboard_path" >/dev/null
done

printf "Быстрая проверка пройдена.\n"
