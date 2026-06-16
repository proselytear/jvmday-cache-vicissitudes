# Demo Script

Start:

```sh
make up
make smoke
make print-links
```

Use Grafana folder `Cache Vicissitudes Lab`.

## Manual curl anchors

```sh
PRODUCT_ID=00000000-0000-0000-0000-000000000001
ACCOUNT_ID=11111111-1111-1111-1111-111111111111

curl -fsS http://localhost:8080/api/products/$PRODUCT_ID/card
curl -fsS -X PATCH http://localhost:8080/api/products/$PRODUCT_ID \
  -H 'Content-Type: application/json' \
  -d '{"name":"Updated during talk"}'
curl -fsS http://localhost:8080/api/admin/demo/check-stale/$PRODUCT_ID
curl -fsS -H 'X-User-Id: user-a' -H 'X-Tenant-Id: tenant-1' -H 'X-Role: MANAGER' \
  http://localhost:8080/api/accounts/$ACCOUNT_ID
```

## Recommended live order

1. `make demo-00`: show no cache and DB pressure.
2. `make demo-01`: same endpoint, warm Redis, lower latency.
3. `make demo-03`: update product and show stale cached version.
4. `make demo-04`: show basic eviction and name its limits.
5. `make demo-05`: enable invalidation failure and show stale after a successful update.
6. `make demo-06`: false 404 after product creation.
7. `make demo-07`: unauthorized user gets cached account DTO.
8. `make demo-08`: unauthorized user receives 403; discuss key cardinality.
9. `make demo-09`: wait for hot TTL and show loader fan-out.
10. `make demo-10`: single-flight reduces fan-out.
11. `make demo-11`: two pods, app-a local stale data.
12. `make demo-12`: legacy cache payload triggers deserialization fallback.
13. `make demo-13`: clear Redis and watch DB pressure.
14. `make demo-14`: compare fail-open and fail-closed.
15. `make demo-15`: reference checklist.

