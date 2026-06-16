SHELL := /bin/sh
DC ?= docker compose
DC_TWO ?= docker compose -f docker-compose.two-pods.yml
BASE_URL ?= http://localhost:8080
K6_BASE_URL ?= http://app:8080
PRODUCT_ID ?= 00000000-0000-0000-0000-000000000001
ACCOUNT_ID ?= 11111111-1111-1111-1111-111111111111

.PHONY: build test up up-two-pods down restart logs app-logs ps seed reset warm-cache clear-cache restart-redis stop-redis start-redis print-links smoke \
	k6-baseline k6-cache k6-warm-cold k6-stale k6-stale-fixed k6-invalidation-failure k6-negative k6-security-bug k6-security-safe k6-stampede k6-stampede-protected k6-local-cache k6-serialization k6-cold-cache k6-redis-outage \
	demo-00 demo-01 demo-02 demo-03 demo-04 demo-05 demo-06 demo-07 demo-08 demo-09 demo-10 demo-11 demo-12 demo-13 demo-14 demo-15

build:
	./gradlew clean bootJar

test:
	./gradlew clean test

up:
	$(DC) up --build -d

up-two-pods:
	$(DC_TWO) up --build -d

down:
	$(DC) down
	$(DC_TWO) down

restart:
	$(DC) restart app

logs:
	$(DC) logs -f --tail=200

app-logs:
	$(DC) logs -f --tail=200 app

ps:
	$(DC) ps

seed:
	scripts/seed.sh

reset:
	scripts/reset.sh

warm-cache:
	scripts/warm-cache.sh

clear-cache:
	scripts/clear-cache.sh

restart-redis:
	scripts/restart-redis.sh

stop-redis:
	$(DC) stop redis

start-redis:
	$(DC) start redis

k6-baseline:
	scripts/run-k6.sh load/k6/00-baseline-no-cache.js

k6-cache:
	scripts/run-k6.sh load/k6/01-cacheable-happy-path.js

k6-warm-cold:
	scripts/run-k6.sh load/k6/02-warm-vs-cold-cache.js

k6-stale:
	scripts/run-k6.sh load/k6/03-stale-data-bug.js

k6-stale-fixed:
	scripts/run-k6.sh load/k6/04-stale-data-fixed.js

k6-invalidation-failure:
	scripts/run-k6.sh load/k6/05-cache-aside-failure.js

k6-negative:
	scripts/run-k6.sh load/k6/06-negative-caching.js

k6-security-bug:
	scripts/run-k6.sh load/k6/07-cache-key-security-bug.js

k6-security-safe:
	scripts/run-k6.sh load/k6/08-cache-key-safe.js

k6-stampede:
	scripts/run-k6.sh load/k6/09-cache-stampede-bug.js

k6-stampede-protected:
	scripts/run-k6.sh load/k6/10-cache-stampede-protected.js

k6-local-cache:
	scripts/run-k6.sh load/k6/11-local-cache-two-pods.js

k6-serialization:
	scripts/run-k6.sh load/k6/12-serialization-release-bug.js

k6-cold-cache:
	scripts/run-k6.sh load/k6/13-cold-cache-db-collapse.js

k6-redis-outage:
	scripts/run-k6.sh load/k6/14-redis-outage.js

demo-00:
	scripts/demo.sh 00-baseline-no-cache load/k6/00-baseline-no-cache.js "02 Baseline vs Redis"

demo-01:
	scripts/demo.sh 01-cacheable-happy-path load/k6/01-cacheable-happy-path.js "02 Baseline vs Redis"

demo-02:
	scripts/demo.sh 02-warm-vs-cold-cache load/k6/02-warm-vs-cold-cache.js "02 Baseline vs Redis"

demo-03:
	scripts/demo.sh 03-stale-data-bug load/k6/03-stale-data-bug.js "03 Correctness / Stale Data"

demo-04:
	scripts/demo.sh 04-stale-data-fixed load/k6/04-stale-data-fixed.js "03 Correctness / Stale Data"

demo-05:
	scripts/demo.sh 05-cache-aside-failure load/k6/05-cache-aside-failure.js "04 Invalidation Failures"

demo-06:
	scripts/demo.sh 06-negative-caching-bug load/k6/06-negative-caching.js "06 Negative Caching"

demo-07:
	scripts/demo.sh 07-cache-key-security-bug load/k6/07-cache-key-security-bug.js "07 Cache Key Security"

demo-08:
	scripts/demo.sh 08-cache-key-safe-cardinality-tradeoff load/k6/08-cache-key-safe.js "07 Cache Key Security"

demo-09:
	scripts/demo.sh 09-cache-stampede-bug load/k6/09-cache-stampede-bug.js "05 Cache Stampede"

demo-10:
	scripts/demo.sh 10-cache-stampede-protected load/k6/10-cache-stampede-protected.js "05 Cache Stampede"

demo-11:
	$(DC_TWO) up --build -d
	scripts/demo.sh 11-local-cache-caffeine-bug load/k6/11-local-cache-two-pods.js "08 Local Cache + Redis"

demo-12:
	scripts/demo.sh 12-serialization-release-bug load/k6/12-serialization-release-bug.js "09 Serialization / Release"

demo-13:
	scripts/demo.sh 13-cold-cache-db-collapse load/k6/13-cold-cache-db-collapse.js "10 Cold Cache / Redis Outage"

demo-14:
	scripts/demo.sh 14-redis-outage load/k6/14-redis-outage.js "10 Cold Cache / Redis Outage"

demo-15:
	scripts/demo.sh 15-final-reference load/k6/final-reference-smoke.js "01 Cache Lab Overview"

print-links:
	scripts/print-links.sh

smoke:
	scripts/smoke-test.sh

