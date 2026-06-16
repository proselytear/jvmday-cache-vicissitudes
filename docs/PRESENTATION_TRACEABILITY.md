# Presentation Traceability

| Talk problem | Branch | k6 | Dashboard | Metrics / logs |
| --- | --- | --- | --- | --- |
| Baseline latency and DB pressure | `demo/00-baseline-no-cache` | `00-baseline-no-cache.js` | `02 Baseline vs Redis` | `http_server_requests_seconds_bucket`, `hikaricp_connections_pending`, `pg_stat_database_xact_commit` |
| Redis happy path | `demo/01-cacheable-happy-path` | `01-cacheable-happy-path.js` | `02 Baseline vs Redis` | `cache_demo_product_card_db_load_duration_seconds_count`, `redis_commands_processed_total` |
| Warm versus cold | `demo/02-warm-vs-cold-cache` | `02-warm-vs-cold-cache.js` | `02 Baseline vs Redis` | `cache_demo_cold_cache_rebuilds_total`, HTTP latency |
| Stale data bug | `demo/03-stale-data-bug` | `03-stale-data-bug.js` | `03 Correctness / Stale Data` | `cache_demo_stale_reads_total`, log `cache_stale_read_detected` |
| Eviction fix | `demo/04-stale-data-fixed` | `04-stale-data-fixed.js` | `03 Correctness / Stale Data` | stale reads stop after update |
| Invalidation failure | `demo/05-cache-aside-failure` | `05-cache-aside-failure.js` | `04 Invalidation Failures` | `cache_demo_cache_eviction_errors_total`, log `cache_eviction_failed` |
| Negative caching | `demo/06-negative-caching-bug` | `06-negative-caching.js` | `06 Negative Caching` | `cache_demo_negative_cache_hits_total`, `cache_demo_not_found_after_create_total` |
| Auth cache key bug | `demo/07-cache-key-security-bug` | `07-cache-key-security-bug.js` | `07 Cache Key Security` | `cache_demo_auth_mismatch_total`, log `auth_mismatch_detected` |
| Safe auth boundary | `demo/08-cache-key-safe-cardinality-tradeoff` | `08-cache-key-safe.js` | `07 Cache Key Security` | account 403 rate, no auth mismatch |
| Stampede bug | `demo/09-cache-stampede-bug` | `09-cache-stampede-bug.js` | `05 Cache Stampede` | `cache_demo_cache_loader_invocations_total`, Hikari pending |
| Stampede protection | `demo/10-cache-stampede-protected` | `10-cache-stampede-protected.js` | `05 Cache Stampede` | fewer loader invocations, lower p99 |
| Local cache divergence | `demo/11-local-cache-caffeine-bug` | `11-local-cache-two-pods.js` | `08 Local Cache + Redis` | `cache_demo_local_cache_stale_reads_total` |
| Serialization compatibility | `demo/12-serialization-release-bug` | `12-serialization-release-bug.js` | `09 Serialization / Release` | `cache_demo_deserialization_errors_total`, `cache_demo_db_fallback_total` |
| Cold cache DB collapse | `demo/13-cold-cache-db-collapse` | `13-cold-cache-db-collapse.js` | `10 Cold Cache / Redis Outage` | `cache_demo_cold_cache_rebuilds_total`, Hikari pending, HTTP p99 |
| Redis outage | `demo/14-redis-outage` | `14-redis-outage.js` | `10 Cold Cache / Redis Outage` | `cache_demo_redis_outage_fallback_total`, 503 rate |
| Reference implementation | `demo/15-final-reference` | `final-reference-smoke.js` | `11 Final Reference` | all core health, HTTP, cache, Redis, DB, correctness, and log signals |
