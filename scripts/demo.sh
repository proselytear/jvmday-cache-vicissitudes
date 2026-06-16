#!/usr/bin/env sh
set -eu

SCENARIO="${1:?scenario required}"
SCRIPT="${2:?k6 script required}"
DASHBOARD="${3:?dashboard title required}"
BASE_URL="${BASE_URL:-http://localhost:8080}"
PRODUCT_ID="${PRODUCT_ID:-00000000-0000-0000-0000-000000000001}"
ACCOUNT_ID="${ACCOUNT_ID:-11111111-1111-1111-1111-111111111111}"

printf "Checking app health...\n"
curl -fsS "$BASE_URL/actuator/health" >/dev/null

printf "Reset and configure scenario %s...\n" "$SCENARIO"
curl -fsS -X POST "$BASE_URL/api/admin/demo/reset" >/dev/null
curl -fsS -X POST "$BASE_URL/api/admin/demo/scenario/$SCENARIO" >/dev/null

printf "Running k6: %s\n" "$SCRIPT"
scripts/run-k6.sh "$SCRIPT"

cat <<EOF

Links:
  App:        $BASE_URL
  Grafana:    http://localhost:3000/dashboards
  Dashboard:  $DASHBOARD

Expected metrics:
  http_server_requests_seconds_bucket
  hikaricp_connections_active / hikaricp_connections_pending
  cache_demo_cache_loader_invocations_total
  cache_demo_stale_reads_total / cache_demo_auth_mismatch_total / cache_demo_redis_outage_fallback_total as applicable
  redis_commands_processed_total
  pg_stat_database_xact_commit

Manual checks:
  curl -fsS $BASE_URL/api/admin/demo/state
  curl -fsS $BASE_URL/api/products/$PRODUCT_ID/card
  curl -fsS -H 'X-User-Id: user-a' -H 'X-Tenant-Id: tenant-1' -H 'X-Role: MANAGER' $BASE_URL/api/accounts/$ACCOUNT_ID
EOF

