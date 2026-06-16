#!/usr/bin/env sh
set -eu

BASE_URL="${BASE_URL:-http://localhost:8080}"
PRODUCT_ID="${PRODUCT_ID:-00000000-0000-0000-0000-000000000001}"
ACCOUNT_ID="${ACCOUNT_ID:-11111111-1111-1111-1111-111111111111}"

curl -fsS "$BASE_URL/actuator/health"
printf "\n"
curl -fsS "$BASE_URL/actuator/prometheus" | grep -E "http_server_requests|cache_demo" >/dev/null
curl -fsS "$BASE_URL/api/products/$PRODUCT_ID/card" >/dev/null
curl -fsS -H "X-User-Id: user-a" -H "X-Tenant-Id: tenant-1" -H "X-Role: MANAGER" "$BASE_URL/api/accounts/$ACCOUNT_ID" >/dev/null

printf "smoke ok\n"

