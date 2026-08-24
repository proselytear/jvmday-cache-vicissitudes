#!/usr/bin/env sh
set -eu

ROOT_DIR="$(CDPATH='' cd -- "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

for command_name in docker jq; do
  if ! command -v "$command_name" >/dev/null 2>&1; then
    printf "Для проверки требуется команда: %s\n" "$command_name" >&2
    exit 1
  fi
done

for script in scripts/*.sh; do
  sh -n "$script"
done

if command -v shellcheck >/dev/null 2>&1; then
  shellcheck -x scripts/*.sh
fi

for dashboard in infrastructure/grafana/dashboards/*.json; do
  jq -e '.uid and .title and (.panels | type == "array")' "$dashboard" >/dev/null
  if ! jq -e '
      ([.. | objects | select(.matcher?.id == "byName") | .matcher.options]
       - [.. | objects | .legendFormat? // empty] | length) == 0
    ' "$dashboard" >/dev/null; then
    printf "В %s есть настройка поля без соответствующей легенды.\n" "$dashboard" >&2
    exit 1
  fi
done

duplicate_uids="$({
  for dashboard in infrastructure/grafana/dashboards/*.json; do
    jq -r '.uid' "$dashboard"
  done
} | sort | uniq -d)"
if [ -n "$duplicate_uids" ]; then
  printf "Повторяющиеся UID дашбордов:\n%s\n" "$duplicate_uids" >&2
  exit 1
fi

docker compose config --quiet
docker compose -f docker-compose.two-pods.yml config --quiet

printf "Статическая проверка репозитория пройдена.\n"
