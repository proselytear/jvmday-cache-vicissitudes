#!/usr/bin/env sh
set -eu

SCRIPT="${1:?usage: scripts/run-k6.sh load/k6/<script>.js}"
shift || true

CASE_SCRIPT="${SCRIPT#load/k6/}"
BASE_URL="${K6_BASE_URL:-${BASE_URL:-http://app:8080}}"

docker compose run --rm \
  -e BASE_URL="$BASE_URL" \
  -e APP_A_URL="${APP_A_URL:-http://app-a:8080}" \
  -e APP_B_URL="${APP_B_URL:-http://app-b:8080}" \
  k6 run "/scripts/$CASE_SCRIPT" "$@"

