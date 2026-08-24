#!/usr/bin/env sh
set -eu

ROOT_DIR="$(CDPATH='' cd -- "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

GRAFANA_URL="${GRAFANA_URL:-http://localhost:${HOST_GRAFANA_PORT:-3000}}"
MIMIR_URL="${MIMIR_URL:-http://localhost:${HOST_MIMIR_PORT:-9009}}"
LOKI_URL="${LOKI_URL:-http://localhost:${HOST_LOKI_PORT:-3100}}"
TEMPO_URL="${TEMPO_URL:-http://localhost:${HOST_TEMPO_PORT:-3200}}"
ALLOY_URL="${ALLOY_URL:-http://localhost:${HOST_ALLOY_PORT:-12345}}"
GRAFANA_ADMIN_USER="${GRAFANA_ADMIN_USER:-admin}"
GRAFANA_ADMIN_PASSWORD="${GRAFANA_ADMIN_PASSWORD:-admin}"

for command_name in curl jq sed; do
  if ! command -v "$command_name" >/dev/null 2>&1; then
    printf "Для проверки требуется команда: %s\n" "$command_name" >&2
    exit 1
  fi
done

curl -fsS "$GRAFANA_URL/api/health" >/dev/null
for endpoint in "$MIMIR_URL/ready" "$LOKI_URL/ready" "$TEMPO_URL/ready" "$ALLOY_URL/-/healthy"; do
  curl -fsS "$endpoint" >/dev/null
done

for dashboard in infrastructure/grafana/dashboards/*.json; do
  uid="$(jq -r '.uid' "$dashboard")"
  expected_title="$(jq -r '.title' "$dashboard")"
  loaded_dashboard="$(curl -fsS -u "$GRAFANA_ADMIN_USER:$GRAFANA_ADMIN_PASSWORD" \
    "$GRAFANA_URL/api/dashboards/uid/$uid")"
  loaded_title="$(printf '%s' "$loaded_dashboard" | jq -r '.dashboard.title')"
  if [ "$loaded_title" != "$expected_title" ]; then
    printf "Grafana загрузила неверный заголовок для %s: %s\n" "$uid" "$loaded_title" >&2
    exit 1
  fi

  jq -r '.panels[] | select(.datasource.type == "prometheus") | .targets[]?.expr // empty' "$dashboard" \
    | while IFS= read -r expression; do
        # shellcheck disable=SC2016
        query="$(printf '%s' "$expression" | sed 's/\$__range/15m/g')"
        response="$(curl -fsS -G --data-urlencode "query=$query" \
          "$MIMIR_URL/prometheus/api/v1/query")"
        if [ "$(printf '%s' "$response" | jq -r '.status')" != "success" ]; then
          printf "Mimir отклонил PromQL из %s:\n%s\n" "$dashboard" "$query" >&2
          exit 1
        fi
      done
done

for metric in 'up{job="spring-app"}' pg_up redis_up; do
  response="$(curl -fsS -G --data-urlencode "query=$metric" \
    "$MIMIR_URL/prometheus/api/v1/query")"
  if ! printf '%s' "$response" | jq -e '.data.result | any(.value[1] == "1")' >/dev/null; then
    printf "Mimir не видит работающую цель %s.\n" "$metric" >&2
    exit 1
  fi
done

printf "Работающий стек, дашборды и PromQL проверены.\n"
