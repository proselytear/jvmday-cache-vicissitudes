#!/usr/bin/env sh
set -eu

BASE_URL="${BASE_URL:-http://localhost:8080}"
HOST_APP_B_URL="${HOST_APP_B_URL:-}"
DC="${DC:-docker compose}"

restore_redis() {
  # DC намеренно раскрывается в несколько аргументов.
  # shellcheck disable=SC2086
  $DC start redis >/dev/null 2>&1 || true
}

wait_for_redis() {
  attempt=1
  # DC намеренно раскрывается в несколько аргументов.
  # shellcheck disable=SC2086
  until [ "$($DC exec -T redis redis-cli ping 2>/dev/null || true)" = "PONG" ]; do
    if [ "$attempt" -ge "${RECOVERY_RETRIES:-30}" ]; then
      printf "Redis не восстановился после отказного сценария.\n" >&2
      return 1
    fi
    sleep "${RECOVERY_SLEEP_SECONDS:-1}"
    attempt=$((attempt + 1))
  done
}

wait_for_reset() {
  base_url="$1"
  attempt=1
  until curl -fsS -X POST "$base_url/api/admin/demo/reset" >/dev/null 2>&1; do
    if [ "$attempt" -ge "${RECOVERY_RETRIES:-30}" ]; then
      printf "Приложение не восстановилось после перезапуска Redis: %s\n" "$base_url" >&2
      return 1
    fi
    sleep "${RECOVERY_SLEEP_SECONDS:-1}"
    attempt=$((attempt + 1))
  done
}

configure_instance() {
  base_url="$1"
  curl -fsS -X POST "$base_url/api/admin/demo/reset" >/dev/null
  curl -fsS -X POST "$base_url/api/admin/demo/scenario/14-redis-outage" >/dev/null
}
trap restore_redis EXIT INT TERM

configure_instance "$BASE_URL"
if [ -n "$HOST_APP_B_URL" ]; then
  configure_instance "$HOST_APP_B_URL"
fi
curl -fsS -X POST "$BASE_URL/api/admin/cache/warm" >/dev/null

printf "Останавливаем Redis; приложение продолжает работать.\n"
# DC намеренно раскрывается в несколько аргументов.
# shellcheck disable=SC2086
$DC stop redis

SKIP_OUTAGE_SETUP=true scripts/run-k6.sh load/k6/14-redis-outage.js

printf "Снова запускаем Redis.\n"
restore_redis
wait_for_redis
# Неудачный вызов Redis открывает автоматический выключатель на пять секунд.
sleep "${REDIS_CIRCUIT_RECOVERY_SECONDS:-6}"
wait_for_reset "$BASE_URL"
if [ -n "$HOST_APP_B_URL" ]; then
  wait_for_reset "$HOST_APP_B_URL"
fi
# Сброс может пройти, пока автоматический выключатель после предыдущей попытки
# еще открыт. Перед прогревом даем обоим экземплярам выйти из этого окна.
sleep "${REDIS_CIRCUIT_RECOVERY_SECONDS:-6}"
trap - EXIT INT TERM
