# Cache Vicissitudes Lab

Demo lab for the talk "Превратности кэша: как Redis спасает latency и тихо ломает корректность в сервисах".

The repository is a Spring Boot 4 / Java 25 service with PostgreSQL, Redis, Caffeine, Flyway, Actuator, Micrometer, OpenTelemetry, Grafana Mimir, Loki, Alloy, Tempo, exporters, and k6 scenarios. It is built to show the arc of a cache rollout: latency improves first, then correctness, invalidation, security, stampede, release compatibility, and cold-cache behavior become production problems.

## Verified stack

Spring Boot 4.1.0 is used with Boot 4 artifact names:

- `org.springframework.boot:spring-boot-starter-webmvc`
- `org.springframework.boot:spring-boot-starter-data-jpa`
- `org.springframework.boot:spring-boot-starter-data-redis`
- `org.springframework.boot:spring-boot-starter-flyway`
- `org.springframework.boot:spring-boot-starter-micrometer-metrics`
- `org.springframework.boot:spring-boot-starter-opentelemetry`
- `io.micrometer:micrometer-registry-prometheus`
- `com.fasterxml.jackson.core:jackson-databind` and `com.fasterxml.jackson.datatype:jackson-datatype-jsr310` for Redis cache payload compatibility with Spring Data Redis' Jackson 2 serializer

The Dockerfile uses the official Eclipse Temurin `25-jdk` image. The compose stack pins PostgreSQL `16-alpine`, Redis `7.4-alpine`, Grafana `12.0.2`, Mimir `2.16.0`, Loki `3.5.0`, Alloy `v1.9.1`, Tempo `2.8.1`, redis_exporter `v1.70.0`, postgres_exporter `v0.17.1`, and k6 `1.0.0`.

## Quick start

```sh
cp .env.example .env
make up
make smoke
make print-links
```

Open:

- App: http://localhost:8080
- Grafana: http://localhost:3000, `admin` / `admin`
- Actuator metrics: http://localhost:8080/actuator/prometheus

## Demo flow

```sh
make demo-00
make demo-01
make demo-02
make demo-03
make demo-04
make demo-05
make demo-06
make demo-07
make demo-08
make demo-09
make demo-10
make demo-11
make demo-12
make demo-13
make demo-14
make demo-15
```

Each `demo-*` target resets state, applies the scenario, runs the corresponding k6 script, and prints links, expected metrics, and manual curl checks.

## Branches

Run this once after the initial commit if branches were not already created:

```sh
scripts/create-demo-branches.sh
```

Expected branches:

- `demo/00-baseline-no-cache`
- `demo/01-cacheable-happy-path`
- `demo/02-warm-vs-cold-cache`
- `demo/03-stale-data-bug`
- `demo/04-stale-data-fixed`
- `demo/05-cache-aside-failure`
- `demo/06-negative-caching-bug`
- `demo/07-cache-key-security-bug`
- `demo/08-cache-key-safe-cardinality-tradeoff`
- `demo/09-cache-stampede-bug`
- `demo/10-cache-stampede-protected`
- `demo/11-local-cache-caffeine-bug`
- `demo/12-serialization-release-bug`
- `demo/13-cold-cache-db-collapse`
- `demo/14-redis-outage`
- `demo/15-final-reference`

Every branch contains `docs/BRANCH.md` and sets `cache-lab.demo.default-scenario` for that branch.

## Main endpoints

Product:

- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `POST /api/products`
- `GET /api/products/by-sku/{sku}`

Catalog:

- `GET /api/catalog/pages/{page}`

Account demo:

- `GET /api/accounts/{accountId}`
- `POST /api/accounts/{accountId}/grant`
- `POST /api/accounts/{accountId}/revoke`

Use these account headers:

```http
X-User-Id: user-a
X-Tenant-Id: tenant-1
X-Role: MANAGER
```

Admin:

- `POST /api/admin/demo/reset`
- `POST /api/admin/demo/seed`
- `POST /api/admin/demo/scenario/{scenario}`
- `POST /api/admin/demo/db-delay?scenario=product-card&ms=100`
- `POST /api/admin/cache/warm`
- `POST /api/admin/cache/clear`
- `POST /api/admin/demo/redis-mode?mode=fail-open`
- `POST /api/admin/demo/invalidation-failure?enabled=true`
- `GET /api/admin/demo/state`
- `GET /api/admin/demo/check-stale/{productId}`

Known IDs:

- Product: `00000000-0000-0000-0000-000000000001`
- Account: `11111111-1111-1111-1111-111111111111`

## Observability

Alloy scrapes `/actuator/prometheus`, redis_exporter, and postgres_exporter, then writes metrics to Mimir. The app writes JSON logs to `/var/log/cache-lab/*.log`, Alloy forwards them to Loki, and traces go to Alloy OTLP then Tempo. Grafana provisions all datasources and dashboards automatically.

Read:

- `docs/DEMO_SCRIPT.md`
- `docs/PRESENTATION_TRACEABILITY.md`
- `docs/METRICS.md`
- `docs/DASHBOARDS.md`
- `docs/OBSERVABILITY.md`
- `docs/INCIDENT_PLAYBOOK.md`

## Known limitations

This is a local conference demo, not a production deployment. It does not include Kubernetes, Redis Cluster, Kafka, Keycloak, or a frontend framework. The service exposes scenario toggles through admin endpoints so each branch and each Make target can reproduce a specific failure deterministically.
