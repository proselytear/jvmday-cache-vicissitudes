SHELL := /bin/sh
.DEFAULT_GOAL := help

ifneq (,$(wildcard .env))
include .env
endif

SINGLE_BASE_URL ?= http://localhost:$(or $(HOST_APP_PORT),8080)
TALK_BASE_URL ?= http://localhost:$(or $(HOST_APP_A_PORT),8081)
TALK_APP_B_URL ?= http://localhost:$(or $(HOST_APP_B_PORT),8082)
BASE_URL ?= $(SINGLE_BASE_URL)
OBSERVABILITY_HEALTH_URLS = "http://localhost:$(or $(HOST_MIMIR_PORT),9009)/ready" "http://localhost:$(or $(HOST_LOKI_PORT),3100)/ready" "http://localhost:$(or $(HOST_TEMPO_PORT),3200)/ready" "http://localhost:$(or $(HOST_ALLOY_PORT),12345)/-/healthy"

export BASE_URL GRAFANA_ADMIN_USER GRAFANA_ADMIN_PASSWORD
export HOST_APP_PORT HOST_APP_A_PORT HOST_APP_B_PORT HOST_POSTGRES_PORT HOST_REDIS_PORT
export HOST_GRAFANA_PORT HOST_MIMIR_PORT HOST_LOKI_PORT HOST_TEMPO_PORT HOST_ALLOY_PORT
export HOST_OTLP_GRPC_PORT HOST_OTLP_HTTP_PORT HOST_POSTGRES_EXPORTER_PORT HOST_REDIS_EXPORTER_PORT

DC ?= docker compose
DC_TWO ?= docker compose -f docker-compose.two-pods.yml
K6_BASE_URL ?= http://app:8080
PRODUCT_ID ?= 00000000-0000-0000-0000-000000000001
ACCOUNT_ID ?= 11111111-1111-1111-1111-111111111111
TALK_ENV = BASE_URL="$(TALK_BASE_URL)" K6_BASE_URL="http://app-a:8080" APP_A_URL="http://app-a:8080" APP_B_URL="http://app-b:8080" HOST_APP_B_URL="$(TALK_APP_B_URL)" USE_APP_POOL=true DC="$(DC_TWO)"

ifeq ($(SKIP_TALK_UP),true)
DEMO_PREREQUISITE :=
else
DEMO_PREREQUISITE := talk-up
endif

.PHONY: help build test verify verify-static verify-runtime branches verify-branches up up-two-pods talk-up down restart logs app-logs ps seed reset warm-cache clear-cache restart-redis stop-redis start-redis print-links smoke demo-sweep demo-metrics \
	k6-baseline k6-cache k6-warm-cold k6-stale k6-stale-fixed k6-invalidation-failure k6-negative k6-security-bug k6-security-safe k6-stampede k6-stampede-protected k6-local-cache k6-serialization k6-cold-cache k6-hidden-db-degradation k6-redis-outage \
	demo-00 demo-01 demo-02 demo-03 demo-04 demo-05 demo-06 demo-07 demo-08 demo-09 demo-10 demo-11 demo-12 demo-13 demo-14 demo-15 \
	demo-performance demo-cache-race demo-stampede demo-stampede-protected demo-stampede-matrix demo-cold-cache demo-fallback demo-stale-fallback demo-db-degradation demo-outage demo-release

help:
	@printf '%s\n' \
		'make up              - один экземпляр приложения для разработки' \
		'make talk-up         - два экземпляра и весь стек для демонстрации' \
		'make demo-NN         - запустить сценарий 00..15' \
		'make demo-metrics    - наполнить итоговый дашборд' \
		'make smoke           - проверить работающий стек' \
		'make verify-runtime  - проверить стек и запросы дашбордов' \
		'make verify          - статические проверки и тесты' \
		'make verify-branches - проверить демонстрационные ветки' \
		'make down            - остановить локальный стек'

build:
	./gradlew clean bootJar

test:
	./gradlew clean test

verify-static:
	scripts/verify-repository.sh

verify: verify-static test

verify-runtime:
	scripts/verify-runtime.sh

branches:
	scripts/create-demo-branches.sh

verify-branches:
	scripts/verify-demo-branches.sh

up:
	$(DC) up --build -d --remove-orphans
	scripts/wait-for-stack.sh "$(SINGLE_BASE_URL)/actuator/health" "http://localhost:$(or $(HOST_GRAFANA_PORT),3000)/api/health" $(OBSERVABILITY_HEALTH_URLS)

up-two-pods:
	$(DC_TWO) up --build -d --remove-orphans
	scripts/wait-for-stack.sh "$(TALK_BASE_URL)/actuator/health" "$(TALK_APP_B_URL)/actuator/health" "http://localhost:$(or $(HOST_GRAFANA_PORT),3000)/api/health" $(OBSERVABILITY_HEALTH_URLS)

talk-up:
	DEMO_SCENARIO=final-reference $(DC_TWO) up --build -d --remove-orphans
	scripts/wait-for-stack.sh "$(TALK_BASE_URL)/actuator/health" "$(TALK_APP_B_URL)/actuator/health" "http://localhost:$(or $(HOST_GRAFANA_PORT),3000)/api/health" $(OBSERVABILITY_HEALTH_URLS)

down:
	$(DC_TWO) down --remove-orphans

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

k6-hidden-db-degradation:
	scripts/run-k6.sh load/k6/act7-hidden-db-degradation.js

k6-redis-outage:
	scripts/run-k6.sh load/k6/14-redis-outage.js

demo-00: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 00-baseline-no-cache load/k6/00-baseline-no-cache.js "02 До и после: без кэша и с Redis"

demo-01: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 01-cacheable-happy-path load/k6/01-cacheable-happy-path.js "02 До и после: без кэша и с Redis"

demo-02: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 02-warm-vs-cold-cache load/k6/02-warm-vs-cold-cache.js "02 До и после: без кэша и с Redis"

demo-03: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 03-stale-data-bug load/k6/03-stale-data-bug.js "03 Корректность: устаревшие данные"

demo-04: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 04-stale-data-fixed load/k6/04-stale-data-fixed.js "03 Корректность: устаревшие данные"

demo-05: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 05-cache-aside-failure load/k6/05-cache-aside-failure.js "04 Ошибки инвалидации"

demo-06: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 06-negative-caching-bug load/k6/06-negative-caching.js "06 Негативное кэширование"

demo-07: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 07-cache-key-security-bug load/k6/07-cache-key-security-bug.js "07 Безопасность ключа кэша"

demo-08: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 08-cache-key-safe-cardinality-tradeoff load/k6/08-cache-key-safe.js "07 Безопасность ключа кэша"

demo-09: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 09-cache-stampede-bug load/k6/09-cache-stampede-bug.js "05 Лавина запросов"

demo-10: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 10-cache-stampede-protected load/k6/10-cache-stampede-protected.js "05 Лавина запросов"

demo-11: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 11-local-cache-caffeine-bug load/k6/11-local-cache-two-pods.js "08 Локальный кэш и Redis"

demo-12: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 12-serialization-release-bug load/k6/12-serialization-release-bug.js "09 Сериализация и релиз"

demo-13: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 13-cold-cache-db-collapse load/k6/13-cold-cache-db-collapse.js "10 Холодный кэш и отказ Redis"

demo-14: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo-redis-outage.sh

demo-15: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 15-final-reference load/k6/final-reference-smoke.js "11 Итоговый дашборд"

demo-performance: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/run-k6.sh load/k6/talk-performance-before-after.js

demo-cache-race: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/run-k6.sh load/k6/act3-cache-aside-race.js

demo-stampede: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 09-cache-stampede-bug load/k6/09-cache-stampede-bug.js "05 Лавина запросов"

demo-stampede-protected: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 10-cache-stampede-protected load/k6/10-cache-stampede-protected.js "05 Лавина запросов"

demo-stampede-matrix: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo-stampede-matrix.sh

demo-cold-cache: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 13-cold-cache-db-collapse load/k6/13-cold-cache-db-collapse.js "10 Холодный кэш и отказ Redis"

demo-fallback: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/run-k6.sh load/k6/final-controlled-fallback.js

demo-stale-fallback: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/run-k6.sh load/k6/final-stale-fallback.js

demo-db-degradation: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh hidden-db-degradation load/k6/act7-hidden-db-degradation.js "13 Скрытая деградация БД"

demo-outage: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo-redis-outage.sh

demo-release: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo.sh 12-serialization-release-bug load/k6/12-serialization-release-bug.js "09 Сериализация и релиз"

print-links:
	scripts/print-links.sh

smoke:
	scripts/smoke-test.sh

demo-sweep:
	scripts/demo-sweep.sh

demo-metrics: $(DEMO_PREREQUISITE)
	$(TALK_ENV) scripts/demo-final-dashboard.sh
