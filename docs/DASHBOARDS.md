# Dashboards

All dashboard files live under `infrastructure/grafana/dashboards` and are provisioned automatically.

| Dashboard | Purpose | PromQL / LogQL focus | Scenarios |
| --- | --- | --- | --- |
| `01 Cache Lab Overview` | Global HTTP, DB, Redis, and logs | `http_server_requests_seconds_*`, `hikaricp_*`, `redis_commands_processed_total`, Loki app logs | all |
| `02 Baseline vs Redis` | Compare no cache versus warm Redis | product-card HTTP latency, DB loader count, Hikari pending | 00, 01, 02 |
| `03 Correctness / Stale Data` | Show stale reads after updates | `cache_demo_stale_reads_total`, PATCH count, `cache_stale_read_detected` | 03, 04 |
| `04 Invalidation Failures` | Eviction failure and lag | `cache_demo_cache_eviction_errors_total`, `cache_demo_cache_invalidation_lag_seconds` | 05 |
| `05 Cache Stampede` | Hot key TTL expiry | `cache_demo_cache_loader_invocations_total`, catalog loader duration, Hikari pending | 09, 10 |
| `06 Negative Caching` | False 404 after create | `cache_demo_negative_cache_hits_total`, `cache_demo_not_found_after_create_total` | 06 |
| `07 Cache Key Security` | Unauthorized cache hit | `cache_demo_auth_mismatch_total`, account 403/200 rates, `auth_mismatch_detected` | 07, 08 |
| `08 Local Cache + Redis` | Two-pod local cache divergence | `cache_demo_local_cache_stale_reads_total`, RPS by instance | 11 |
| `09 Serialization / Release` | Legacy cache payload fallback | `cache_demo_deserialization_errors_total`, `cache_demo_db_fallback_total` | 12 |
| `10 Cold Cache / Redis Outage` | DB collapse and outage modes | `cache_demo_cold_cache_rebuilds_total`, `cache_demo_redis_outage_fallback_total`, Redis exporter | 13, 14 |
| `11 Final Reference` | Production-shaped cache guardrails | HTTP latency, loader count, correctness counters, Hikari pending, Loki JSON logs | 15 |
| `11 Traces and Logs` | Trace/log correlation | Loki JSON logs with trace ids | all |
