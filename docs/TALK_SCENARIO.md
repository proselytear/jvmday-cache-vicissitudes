# Talk Scenario

The talk is staged as an investigation.

1. No cache: the product-card endpoint reaches PostgreSQL on every request. p95/p99, DB QPS, and Hikari pending rise.
2. Redis helps: a warm product-card cache lowers latency and DB load.
3. Cold versus warm: the same code has very different behavior before and after warming.
4. Stale data: updating PostgreSQL without eviction returns an old cached version.
5. Eviction helps locally: `@CacheEvict`-style behavior fixes the simplest in-service update path.
6. Invalidation failure: DB update succeeds, eviction fails, and a 200 response hides stale data.
7. Negative caching: a cached NOT_FOUND sentinel causes a false 404 after a product is created.
8. Authorization bug: an account cache key omits security context and leaks a cached DTO.
9. Safer auth boundary: check authorization before using the cache and discuss cardinality tradeoffs.
10. Stampede: TTL expiry on a hot catalog key fans out loader calls into PostgreSQL.
11. Protection: single-flight and TTL jitter reduce loader fan-out.
12. Local cache plus Redis: app-a returns stale Caffeine data after app-b invalidates Redis.
13. Serialization release: old cache payload shape triggers deserialization errors and DB fallback.
14. Cold cache collapse: Redis clear or restart shifts read traffic back to PostgreSQL.
15. Redis outage: fail-open degrades latency, fail-closed protects correctness by returning 503.
16. Final reference: collect the engineering checklist for safe cache rollout.

