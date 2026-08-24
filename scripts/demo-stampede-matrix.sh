#!/usr/bin/env sh
set -eu

for mode in \
  non-locking-sync-false \
  non-locking-sync-true \
  locking-sync-true \
  per-key-guard
do
  printf "\nРежим защиты от лавины: %s\n" "$mode"
  STAMPEDE_MODE="$mode" scripts/run-k6.sh load/k6/act5-sync-matrix.js
  sleep 3
done

printf "\nОткройте дашборд Grafana: 05 Лавина запросов\n"
