#!/usr/bin/env sh
set -eu

HOST_GRAFANA_PORT="${HOST_GRAFANA_PORT:-3000}"
CASE_PAUSE_SECONDS="${CASE_PAUSE_SECONDS:-3}"

run_case() {
  label="$1"
  shift
  printf "\n=== %s ===\n" "$label"
  "$@"
  sleep "$CASE_PAUSE_SECONDS"
}

printf "Ждем исходный сбор метрик...\n"
sleep 12
START_EPOCH="$(date +%s)"

run_case "Попадания, промахи и записи в кэш" \
  env USE_APP_POOL=true CACHE_DURATION=20s TARGET_RPS=120 \
  scripts/run-k6.sh load/k6/01-cacheable-happy-path.js

run_case "Обнаружение устаревших данных" \
  env USE_APP_POOL=true STALE_DURATION=15s \
  scripts/run-k6.sh load/k6/03-stale-data-bug.js

run_case "Корректное удаление из кэша" \
  env USE_APP_POOL=true STALE_FIXED_DURATION=10s STALE_FIXED_VUS=1 \
  scripts/run-k6.sh load/k6/04-stale-data-fixed.js

run_case "Ошибка инвалидации и восстановление" \
  env USE_APP_POOL=true INVALIDATION_DURATION=8s INVALIDATION_VUS=1 \
  scripts/run-k6.sh load/k6/05-cache-aside-failure.js

run_case "Гонка cache-aside и барьер версий" \
  env USE_APP_POOL=true \
  scripts/run-k6.sh load/k6/act3-cache-aside-race.js

run_case "Ошибка ключа кэша при проверке прав" \
  env USE_APP_POOL=true SECURITY_DURATION=15s \
  scripts/run-k6.sh load/k6/07-cache-key-security-bug.js

run_case "Лавина запросов после истечения TTL популярного ключа" \
  env USE_APP_POOL=true STAMPEDE_MODE=non-locking-sync-false \
  STAMPEDE_METRIC_PRIME_WAIT_SECONDS=6 STAMPEDE_DURATION=12s STAMPEDE_RPS=100 \
  scripts/run-k6.sh load/k6/act5-sync-matrix.js

run_case "Расхождение локальных кэшей двух JVM" \
  env USE_APP_POOL=true LOCAL_CACHE_DURATION=18s \
  scripts/run-k6.sh load/k6/11-local-cache-two-pods.js

run_case "Совместимость DTO V1 и V2" \
  env USE_APP_POOL=true SERIALIZATION_DURATION=15s \
  scripts/run-k6.sh load/k6/12-serialization-release-bug.js

run_case "Массовый промах после очистки кэша" \
  env USE_APP_POOL=true COLD_CACHE_RPS=80 COLD_CACHE_KEY_COUNT=30 \
  COLD_CACHE_DB_DELAY_MS=400 WARM_PHASE_DURATION=15s CLEAR_AT=17s \
  COLD_PHASE_START=20s COLD_PHASE_DURATION=15s \
  scripts/run-k6.sh load/k6/13-cold-cache-db-collapse.js

run_case "Ограничитель резервных обращений к БД" \
  env USE_APP_POOL=true CONTROLLED_FALLBACK_RPS=80 \
  CONTROLLED_FALLBACK_KEY_COUNT=1000 CONTROLLED_FALLBACK_DB_DELAY_MS=400 \
  CONTROLLED_FALLBACK_DURATION=10s \
  scripts/run-k6.sh load/k6/final-controlled-fallback.js

run_case "Ограниченно устаревший ответ вместо перегрузки БД" \
  env USE_APP_POOL=true STALE_FALLBACK_RPS=80 STALE_FALLBACK_KEY_COUNT=30 \
  STALE_FALLBACK_DB_DELAY_MS=400 STALE_FALLBACK_DURATION=8s \
  scripts/run-k6.sh load/k6/final-stale-fallback.js

run_case "Redis недоступен: продолжение работы и явный отказ" \
  env USE_APP_POOL=true OUTAGE_FAIL_OPEN_RPS=12 OUTAGE_FAIL_CLOSED_RPS=8 \
  OUTAGE_FAIL_OPEN_DURATION=10s OUTAGE_FAIL_CLOSED_SWITCH_AT=11s \
  OUTAGE_FAIL_CLOSED_START=12s OUTAGE_FAIL_CLOSED_DURATION=8s \
  scripts/demo-redis-outage.sh

run_case "Штатная нагрузка итогового сценария" \
  env USE_APP_POOL=true \
  scripts/run-k6.sh load/k6/final-reference-smoke.js

printf "\nЖдем итоговый сбор метрик...\n"
sleep 12

END_EPOCH="$(date +%s)"
FROM_MS="$(((START_EPOCH - 12) * 1000))"
TO_MS="$(((END_EPOCH + 15) * 1000))"

printf "\nДиапазон итогового дашборда:\n"
printf "http://localhost:%s/d/cache-final-reference/11-metriki-i-otkaznye-testy?orgId=1&from=%s&to=%s&timezone=browser&kiosk&refresh=5s\n" \
  "$HOST_GRAFANA_PORT" "$FROM_MS" "$TO_MS"
