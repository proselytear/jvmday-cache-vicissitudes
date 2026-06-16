# main

Act: final reference and common lab base.

Problem: main contains the complete implementation, infrastructure, dashboards, k6 scripts, docs, and branch creation script.

Default scenario: `final-reference`

Endpoints:
- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`
- `POST /api/admin/demo/scenario/{scenario}`

k6:
- `load/k6/final-reference-smoke.js`

Makefile:
- `make up`
- `make demo-15`
- `make smoke`

Grafana:
- `01 Cache Lab Overview`

Metrics to watch:
- `http_server_requests_seconds_bucket`
- `hikaricp_connections_active`
- `cache_demo_cache_loader_invocations_total`
- `cache_demo_cold_cache_rebuilds_total`

Expected result:
The app starts in the safe final-reference mode with explicit TTLs, versioned prefixes, structured logs, custom correctness metrics, and smoke coverage.

Audience takeaway:
The final cache design is not just "add Redis"; it is a collection of freshness, safety, fallback, and observability decisions.

