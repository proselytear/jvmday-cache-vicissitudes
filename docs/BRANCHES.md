# Branches

Each demo branch is created from `main` by `scripts/create-demo-branches.sh`. The branch changes `cache-lab.demo.default-scenario` and writes `docs/BRANCH.md`.

| Branch | Scenario | k6 script | Dashboard |
| --- | --- | --- | --- |
| `demo/00-baseline-no-cache` | `00-baseline-no-cache` | `load/k6/00-baseline-no-cache.js` | `02 Baseline vs Redis` |
| `demo/01-cacheable-happy-path` | `01-cacheable-happy-path` | `load/k6/01-cacheable-happy-path.js` | `02 Baseline vs Redis` |
| `demo/02-warm-vs-cold-cache` | `02-warm-vs-cold-cache` | `load/k6/02-warm-vs-cold-cache.js` | `02 Baseline vs Redis` |
| `demo/03-stale-data-bug` | `03-stale-data-bug` | `load/k6/03-stale-data-bug.js` | `03 Correctness / Stale Data` |
| `demo/04-stale-data-fixed` | `04-stale-data-fixed` | `load/k6/04-stale-data-fixed.js` | `03 Correctness / Stale Data` |
| `demo/05-cache-aside-failure` | `05-cache-aside-failure` | `load/k6/05-cache-aside-failure.js` | `04 Invalidation Failures` |
| `demo/06-negative-caching-bug` | `06-negative-caching-bug` | `load/k6/06-negative-caching.js` | `06 Negative Caching` |
| `demo/07-cache-key-security-bug` | `07-cache-key-security-bug` | `load/k6/07-cache-key-security-bug.js` | `07 Cache Key Security` |
| `demo/08-cache-key-safe-cardinality-tradeoff` | `08-cache-key-safe-cardinality-tradeoff` | `load/k6/08-cache-key-safe.js` | `07 Cache Key Security` |
| `demo/09-cache-stampede-bug` | `09-cache-stampede-bug` | `load/k6/09-cache-stampede-bug.js` | `05 Cache Stampede` |
| `demo/10-cache-stampede-protected` | `10-cache-stampede-protected` | `load/k6/10-cache-stampede-protected.js` | `05 Cache Stampede` |
| `demo/11-local-cache-caffeine-bug` | `11-local-cache-caffeine-bug` | `load/k6/11-local-cache-two-pods.js` | `08 Local Cache + Redis` |
| `demo/12-serialization-release-bug` | `12-serialization-release-bug` | `load/k6/12-serialization-release-bug.js` | `09 Serialization / Release` |
| `demo/13-cold-cache-db-collapse` | `13-cold-cache-db-collapse` | `load/k6/13-cold-cache-db-collapse.js` | `10 Cold Cache / Redis Outage` |
| `demo/14-redis-outage` | `14-redis-outage` | `load/k6/14-redis-outage.js` | `10 Cold Cache / Redis Outage` |
| `demo/15-final-reference` | `15-final-reference` | `load/k6/final-reference-smoke.js` | `01 Cache Lab Overview` |

