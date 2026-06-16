#!/usr/bin/env sh
set -eu

BASE_URL="${BASE_URL:-http://localhost:8080}"
PRODUCT_ID="${PRODUCT_ID:-00000000-0000-0000-0000-000000000001}"
ACCOUNT_ID="${ACCOUNT_ID:-11111111-1111-1111-1111-111111111111}"

curl -fsS "$BASE_URL/actuator/health"
printf "\n"
curl -fsS "$BASE_URL/actuator/prometheus" | grep -E "http_server_requests|cache_demo" >/dev/null
curl -fsS "$BASE_URL/api/admin/demo/version" >/dev/null
curl -fsS "$BASE_URL/api/products/$PRODUCT_ID/card" >/dev/null
curl -fsS -H "X-User-Id: user-a" -H "X-Tenant-Id: tenant-1" -H "X-Role: MANAGER" "$BASE_URL/api/accounts/$ACCOUNT_ID" >/dev/null

test -f infrastructure/grafana/provisioning/datasources/datasources.yml
test -f infrastructure/grafana/provisioning/dashboards/dashboards.yml
test -f infrastructure/mimir/mimir.yml
test -f infrastructure/alloy/config.alloy
test -f infrastructure/loki/loki.yml

for dashboard in \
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
do
  test -f "infrastructure/grafana/dashboards/$dashboard"
done

printf "smoke ok\n"
