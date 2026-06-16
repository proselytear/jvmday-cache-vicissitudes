# Metrics

All metrics are scraped from `/actuator/prometheus`, redis_exporter, or postgres_exporter and remote-written by Alloy to Mimir.

| Metric | Type | Labels | Created by | Meaning | Dashboard | Scenario |
| --- | --- | --- | --- | --- | --- | --- |
| `http_server_requests_seconds_bucket` | histogram | `method`, `uri`, `status`, `application`, `instance` | Spring MVC Actuator | HTTP latency distribution | 01, 02, 05, 10 | all |
| `hikaricp_connections_active` | gauge | `pool`, `application`, `instance` | Hikari/Micrometer | active DB connections | 01, 02, 05, 10 | baseline, stampede, cold cache |
| `hikaricp_connections_pending` | gauge | `pool`, `application`, `instance` | Hikari/Micrometer | threads waiting for DB connection | 01, 02, 05, 10 | pressure scenarios |
| `cache_demo_product_card_db_load_duration_seconds` | timer | `cache_name`, `endpoint`, `scenario`, `instance` | `DemoMetrics` | product-card DB loader duration | 02 | baseline/cache |
| `cache_demo_cache_loader_invocations_total` | counter | `cache_name`, `scenario`, `endpoint`, `instance` | `DemoMetrics` | cache loader executions | 01, 05 | cache and stampede |
| `cache_demo_stale_reads_total` | counter | `cache_name`, `endpoint`, `instance` | `DemoMetrics` | cached version older than DB version | 03 | stale |
| `cache_demo_cache_eviction_errors_total` | counter | `cache_name`, `instance` | `DemoMetrics` | failed invalidation attempts | 04 | invalidation |
| `cache_demo_cache_invalidation_lag_seconds` | summary | `cache_name`, `instance` | `DemoMetrics` | measured update-to-evict lag | 04 | invalidation |
| `cache_demo_negative_cache_hits_total` | counter | `cache_name`, `endpoint`, `instance` | `DemoMetrics` | NOT_FOUND sentinel hits | 06 | negative caching |
| `cache_demo_not_found_after_create_total` | counter | `cache_name`, `endpoint`, `instance` | `DemoMetrics` | false 404 after create | 06 | negative caching |
| `cache_demo_auth_mismatch_total` | counter | `cache_name`, `endpoint`, `instance` | `DemoMetrics` | unauthorized cached account response | 07 | security |
| `cache_demo_local_cache_stale_reads_total` | counter | `cache_name`, `instance` | `DemoMetrics` | stale Caffeine local cache reads | 08 | two pods |
| `cache_demo_deserialization_errors_total` | counter | `cache_name`, `instance` | `DemoMetrics` | incompatible cache payload | 09 | serialization |
| `cache_demo_db_fallback_total` | counter | `cache_name`, `scenario`, `instance` | `DemoMetrics` | fallback to DB after cache error | 09 | serialization/outage |
| `cache_demo_cold_cache_rebuilds_total` | counter | `cache_name`, `instance` | `DemoMetrics` | cache miss causing rebuild | 10 | cold cache |
| `cache_demo_redis_outage_fallback_total` | counter | `cache_name`, `scenario`, `instance` | `DemoMetrics` | fail-open fallback from Redis outage | 10 | outage |
| `redis_commands_processed_total` | counter | exporter labels | redis_exporter | Redis operations | 01, 10 | cache/outage |
| `redis_memory_used_bytes` | gauge | exporter labels | redis_exporter | Redis memory | 01 | all cache |
| `redis_expired_keys_total` | counter | exporter labels | redis_exporter | TTL expirations | 05 | stampede |
| `redis_evicted_keys_total` | counter | exporter labels | redis_exporter | Redis evictions | 01 | memory pressure |
| `pg_stat_database_xact_commit` | counter | `datname` | postgres_exporter | PostgreSQL transaction commits | 01, 02, 10 | DB pressure |
| `pg_stat_activity_count` | gauge | `datname`, `state` | postgres_exporter | active DB sessions | 01, 10 | DB pressure |

