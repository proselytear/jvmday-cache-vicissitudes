#!/usr/bin/env sh
set -eu

if [ "$#" -eq 0 ]; then
  printf "Использование: %s URL [URL ...]\n" "$0" >&2
  exit 2
fi

WAIT_RETRIES="${WAIT_RETRIES:-90}"
WAIT_SLEEP_SECONDS="${WAIT_SLEEP_SECONDS:-2}"

for url in "$@"; do
  attempt=1
  printf "Ожидание %s\n" "$url"
  until curl -fsS --max-time 3 "$url" >/dev/null 2>&1; do
    if [ "$attempt" -ge "$WAIT_RETRIES" ]; then
      printf "Сервис не стал доступен после %s попыток: %s\n" "$WAIT_RETRIES" "$url" >&2
      exit 1
    fi
    sleep "$WAIT_SLEEP_SECONDS"
    attempt=$((attempt + 1))
  done
done

printf "Стек готов.\n"
