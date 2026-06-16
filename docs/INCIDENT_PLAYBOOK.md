# Incident Playbook

## Stale data

Symptoms:
- `cache_demo_stale_reads_total` increases.
- Loki shows `cache_stale_read_detected`.
- `/api/admin/demo/check-stale/{productId}` returns `stale=true`.

Actions:
- Confirm update path evicts all relevant cache names.
- Check whether another writer exists outside this service.
- Decide whether TTL is a fallback safety net or a correctness mechanism.

## Negative caching

Symptoms:
- `cache_demo_negative_cache_hits_total` increases.
- `cache_demo_not_found_after_create_total` increases.
- Product exists in PostgreSQL but `/by-sku/{sku}` returns 404.

Actions:
- Use shorter TTL for negative entries.
- Evict negative entries on create.
- Decide whether the endpoint can tolerate stale "not found".

## Cache stampede

Symptoms:
- `cache_demo_cache_loader_invocations_total{cache_name="catalog-page"}` spikes.
- Hikari pending rises.
- HTTP p99 rises around TTL expiry.

Actions:
- Add single-flight/request coalescing.
- Add TTL jitter.
- Limit loader concurrency.
- Consider stale-while-refresh for hot keys.

## Redis outage

Symptoms:
- Redis exporter reports failures or no samples.
- `cache_demo_redis_outage_fallback_total` increases.
- Fail-closed path returns 503.

Actions:
- Choose fail-open only for data where stale/missing cache is acceptable.
- Choose fail-closed for correctness/security-sensitive data.
- Rate-limit DB fallback during outage.

