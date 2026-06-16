# Architecture

The app models a catalog and account service:

- `Product`, `ProductPrice`, `ProductInventory`
- `ProductCardDto`, `ProductCardCacheDto`, `CatalogPageDto`
- `Account`, `AccountPermission`, `AccountViewDto`
- `AuditEvent`, `demo_state`, `demo_fault_config`

Cache names:

- `product-card`
- `catalog-page`
- `product-by-sku`
- `account-view`

The demo uses a deliberate cache-aside implementation in `CacheSupport` so each failure mode can be toggled deterministically. Spring Cache and `RedisCacheManager` are still configured to expose Boot cache infrastructure and cache statistics, but the code paths use explicit cache reads/writes to demonstrate failure behavior clearly.

Controlled DB delays happen inside a JDBC connection through `select pg_sleep(?)`. This is intentional: it holds a Hikari connection and makes pool pressure visible under load. Delays are controlled by:

- `POST /api/admin/demo/db-delay?scenario=product-card&ms=100`
- `POST /api/admin/demo/db-delay?scenario=catalog-page&ms=300`
- `POST /api/admin/demo/db-delay?scenario=account&ms=50`

Two-pod mode runs `app-a` and `app-b` with separate in-process Caffeine caches and shared PostgreSQL/Redis. That scenario shows that Redis invalidation does not clear another JVM's local cache.

