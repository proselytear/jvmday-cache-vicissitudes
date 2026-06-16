#!/usr/bin/env sh
set -eu

if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  git init -b main
fi

if ! git rev-parse --verify main >/dev/null 2>&1; then
  git branch -M main
fi

if ! git log --oneline -1 >/dev/null 2>&1; then
  git add .
  git commit -m "Initial cache vicissitudes lab"
fi

create_branch() {
  branch="$1"
  scenario="$2"
  script="$3"
  dashboard="$4"
  act="$5"
  problem="$6"

  git switch main >/dev/null
  if git rev-parse --verify "$branch" >/dev/null 2>&1; then
    printf "Branch %s already exists, skipping\n" "$branch"
    return
  fi

  git switch -c "$branch" >/dev/null
  perl -0pi -e "s/default-scenario: \\\$\{DEMO_SCENARIO:[^}]+}/default-scenario: \\\$\{DEMO_SCENARIO:$scenario}/" src/main/resources/application.yml
  cat > docs/BRANCH.md <<EOF
# $branch

Act: $act

Problem: $problem

Default scenario: \`$scenario\`

Endpoints:
- \`GET /api/products/{productId}/card\`
- \`PATCH /api/products/{productId}\`
- \`GET /api/catalog/pages/{page}\`
- \`GET /api/accounts/{accountId}\`
- \`POST /api/admin/demo/scenario/$scenario\`

k6:
- \`$script\`

Makefile:
- \`make up\`
- \`make demo-${scenario%%-*}\`
- \`scripts/run-k6.sh $script\`

Grafana:
- $dashboard

Metrics to watch:
- \`http_server_requests_seconds_bucket\`
- \`hikaricp_connections_active\`
- \`hikaricp_connections_pending\`
- \`cache_demo_cache_loader_invocations_total\`
- scenario-specific counters described in \`docs/METRICS.md\`

Expected result:
$problem is visible through API responses, structured logs, and Grafana panels.

Audience takeaway:
Cache improves latency only when freshness, invalidation, fallback, key design, and cold-cache behavior are engineered explicitly.
EOF
  git add src/main/resources/application.yml docs/BRANCH.md
  git commit -m "Configure $branch" >/dev/null
}

create_branch "demo/00-baseline-no-cache" "00-baseline-no-cache" "load/k6/00-baseline-no-cache.js" "02 Baseline vs Redis" "Act 1: no cache baseline" "Every read reaches PostgreSQL; p95/p99 and Hikari pressure rise under load."
create_branch "demo/01-cacheable-happy-path" "01-cacheable-happy-path" "load/k6/01-cacheable-happy-path.js" "02 Baseline vs Redis" "Act 2: Redis helps" "Warm Redis cache lowers latency and DB QPS."
create_branch "demo/02-warm-vs-cold-cache" "02-warm-vs-cold-cache" "load/k6/02-warm-vs-cold-cache.js" "02 Baseline vs Redis" "Act 2: warm versus cold" "Cold cache pays the DB cost while warm cache hides it."
create_branch "demo/03-stale-data-bug" "03-stale-data-bug" "load/k6/03-stale-data-bug.js" "03 Correctness / Stale Data" "Act 3: stale data" "Product update does not evict Redis, so cached version lags DB version."
create_branch "demo/04-stale-data-fixed" "04-stale-data-fixed" "load/k6/04-stale-data-fixed.js" "03 Correctness / Stale Data" "Act 3: simple fix" "Eviction on update removes the immediate stale read for this service."
create_branch "demo/05-cache-aside-failure" "05-cache-aside-failure" "load/k6/05-cache-aside-failure.js" "04 Invalidation Failures" "Act 4: failed invalidation" "DB update succeeds while eviction fails, leaving stale cache."
create_branch "demo/06-negative-caching-bug" "06-negative-caching-bug" "load/k6/06-negative-caching.js" "06 Negative Caching" "Act 5: negative caching" "A cached NOT_FOUND sentinel survives creation and returns false 404."
create_branch "demo/07-cache-key-security-bug" "07-cache-key-security-bug" "load/k6/07-cache-key-security-bug.js" "07 Cache Key Security" "Act 6: auth bypass" "Cache key omits security context and returns authorized user's cached DTO."
create_branch "demo/08-cache-key-safe-cardinality-tradeoff" "08-cache-key-safe-cardinality-tradeoff" "load/k6/08-cache-key-safe.js" "07 Cache Key Security" "Act 6: safer key/auth boundary" "Authorization is checked before cache use; unauthorized user receives 403."
create_branch "demo/09-cache-stampede-bug" "09-cache-stampede-bug" "load/k6/09-cache-stampede-bug.js" "05 Cache Stampede" "Act 7: stampede" "Hot TTL expiry fans out loader calls and DB pressure."
create_branch "demo/10-cache-stampede-protected" "10-cache-stampede-protected" "load/k6/10-cache-stampede-protected.js" "05 Cache Stampede" "Act 7: single-flight" "Single-flight and TTL jitter reduce loader fan-out."
create_branch "demo/11-local-cache-caffeine-bug" "11-local-cache-caffeine-bug" "load/k6/11-local-cache-two-pods.js" "08 Local Cache + Redis" "Act 8: local cache divergence" "app-a Caffeine cache remains stale after app-b invalidates Redis."
create_branch "demo/12-serialization-release-bug" "12-serialization-release-bug" "load/k6/12-serialization-release-bug.js" "09 Serialization / Release" "Act 9: release compatibility" "Legacy cache payload triggers deserialization fallback and DB load."
create_branch "demo/13-cold-cache-db-collapse" "13-cold-cache-db-collapse" "load/k6/13-cold-cache-db-collapse.js" "10 Cold Cache / Redis Outage" "Act 10: cold cache" "Redis clear pushes read traffic back to PostgreSQL."
create_branch "demo/14-redis-outage" "14-redis-outage" "load/k6/14-redis-outage.js" "10 Cold Cache / Redis Outage" "Act 10: Redis outage" "Fail-open degrades latency; fail-closed returns 503."
create_branch "demo/15-final-reference" "15-final-reference" "load/k6/final-reference-smoke.js" "01 Cache Lab Overview" "Final: reference implementation" "Safe defaults combine explicit TTLs, metrics, fallback, versioned prefixes, and tests."

git switch main >/dev/null
printf "Demo branches are ready.\n"

