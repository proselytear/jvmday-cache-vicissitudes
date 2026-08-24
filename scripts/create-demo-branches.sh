#!/usr/bin/env sh
set -eu

if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  printf "Команда должна выполняться внутри существующего Git-репозитория.\n" >&2
  exit 1
fi

if ! git rev-parse --verify main >/dev/null 2>&1; then
  printf "В репозитории нет ветки main.\n" >&2
  exit 1
fi

if [ "$(git branch --show-current)" != "main" ]; then
  printf "Переключитесь на main перед созданием демонстрационных веток.\n" >&2
  exit 1
fi

if [ -n "$(git status --porcelain)" ]; then
  printf "Рабочее дерево должно быть чистым. Сначала зафиксируйте изменения.\n" >&2
  exit 1
fi

if ! git config user.name >/dev/null || ! git config user.email >/dev/null; then
  printf "Перед созданием веток настройте git user.name и user.email.\n" >&2
  exit 1
fi

trap 'git switch main >/dev/null 2>&1 || true' EXIT INT TERM

create_branch() {
  branch="$1"
  scenario="$2"
  script="$3"
  dashboard="$4"
  act="$5"
  problem="$6"

  if git rev-parse --verify "$branch" >/dev/null 2>&1; then
    if [ "${RECREATE_DEMO_BRANCHES:-0}" != "1" ]; then
      printf "Ветка %s уже существует. Для пересоздания задайте RECREATE_DEMO_BRANCHES=1.\n" "$branch" >&2
      exit 1
    fi
    git branch -D "$branch" >/dev/null
  fi

  git switch -c "$branch" >/dev/null
  perl -0pi -e "s/default-scenario: \\\$\{DEMO_SCENARIO:[^}]+}/default-scenario: \\\$\{DEMO_SCENARIO:$scenario}/" src/main/resources/application.yml
  cat > docs/BRANCH.md <<EOF
# $branch

$act

Проблема: $problem

Сценарий по умолчанию: \`$scenario\`

Основные HTTP-точки:
- \`GET /api/products/{productId}/card\`
- \`PATCH /api/products/{productId}\`
- \`GET /api/catalog/pages/{page}\`
- \`GET /api/accounts/{accountId}\`
- \`POST /api/admin/demo/scenario/$scenario\`

k6:
- \`$script\`

Команды Makefile:
- \`make talk-up\`
- \`make demo-${scenario%%-*}\`

Grafana:
- $dashboard

Метрики для проверки:
- \`http_server_requests_seconds_bucket\`
- \`hikaricp_connections_active\`
- \`hikaricp_connections_pending\`
- \`cache_demo_cache_loader_invocations_total\`
- счетчики конкретного сценария из \`docs/METRICS.md\`

Проверка:
Запустите \`make demo-${scenario%%-*}\` и проверьте утверждения k6 вместе с указанным дашбордом Grafana.

Тезис доклада:
$problem
EOF
  git add src/main/resources/application.yml docs/BRANCH.md
  git commit -m "Настроить $branch" >/dev/null
  git switch main >/dev/null
}

create_branch "demo/00-baseline-no-cache" "00-baseline-no-cache" "load/k6/00-baseline-no-cache.js" "02 До и после: без кэша и с Redis" "Акт 1: исходная система без кэша" "Каждое чтение доходит до PostgreSQL, поэтому под нагрузкой растут p95/p99 и ожидание соединений Hikari."
create_branch "demo/01-cacheable-happy-path" "01-cacheable-happy-path" "load/k6/01-cacheable-happy-path.js" "02 До и после: без кэша и с Redis" "Акт 2: Redis помогает" "Прогретый Redis снижает задержку и частоту обращений к БД."
create_branch "demo/02-warm-vs-cold-cache" "02-warm-vs-cold-cache" "load/k6/02-warm-vs-cold-cache.js" "02 До и после: без кэша и с Redis" "Акт 2: прогретый и холодный кэш" "Холодный кэш оплачивает загрузку из БД, а прогретый скрывает эту стоимость."
create_branch "demo/03-stale-data-bug" "03-stale-data-bug" "load/k6/03-stale-data-bug.js" "03 Корректность: устаревшие данные" "Акт 3: устаревшие данные" "После изменения товара Redis не очищается, поэтому версия в кэше отстает от версии в БД."
create_branch "demo/04-stale-data-fixed" "04-stale-data-fixed" "load/k6/04-stale-data-fixed.js" "03 Корректность: устаревшие данные" "Акт 3: простое исправление" "Инвалидация после изменения устраняет немедленное чтение устаревших данных в этом сервисе."
create_branch "demo/05-cache-aside-failure" "05-cache-aside-failure" "load/k6/05-cache-aside-failure.js" "04 Ошибки инвалидации" "Акт 3: сбой инвалидации" "Изменение в БД проходит, а очистка кэша завершается ошибкой. В кэше остаются устаревшие данные."
create_branch "demo/06-negative-caching-bug" "06-negative-caching-bug" "load/k6/06-negative-caching.js" "06 Негативное кэширование" "Акт 3: негативное кэширование" "Сохраненный маркер NOT_FOUND переживает создание товара и приводит к ложному ответу 404."
create_branch "demo/07-cache-key-security-bug" "07-cache-key-security-bug" "load/k6/07-cache-key-security-bug.js" "07 Безопасность ключа кэша" "Акт 3: обход авторизации" "Ключ не учитывает контекст доступа, поэтому другой пользователь получает ранее сохраненный DTO."
create_branch "demo/08-cache-key-safe-cardinality-tradeoff" "08-cache-key-safe-cardinality-tradeoff" "load/k6/08-cache-key-safe.js" "07 Безопасность ключа кэша" "Акт 3: безопасная граница авторизации" "Проверка доступа выполняется до обращения к кэшу, поэтому пользователь без прав получает 403."
create_branch "demo/09-cache-stampede-bug" "09-cache-stampede-bug" "load/k6/09-cache-stampede-bug.js" "05 Лавина запросов" "Акт 4: одновременное истечение TTL" "Истечение TTL популярного ключа вызывает множество загрузок и рост давления на БД."
create_branch "demo/10-cache-stampede-protected" "10-cache-stampede-protected" "load/k6/10-cache-stampede-protected.js" "05 Лавина запросов" "Акт 4: single-flight" "Single-flight и случайный разброс TTL уменьшают число одновременных загрузок."
create_branch "demo/11-local-cache-caffeine-bug" "11-local-cache-caffeine-bug" "load/k6/11-local-cache-two-pods.js" "08 Локальный кэш и Redis" "Акт 6: расхождение локальных кэшей" "Локальный кэш Caffeine в app-a остается устаревшим после инвалидации Redis через app-b."
create_branch "demo/12-serialization-release-bug" "12-serialization-release-bug" "load/k6/12-serialization-release-bug.js" "09 Сериализация и релиз" "Акт 5: совместимость релизов" "Старый объект в кэше вызывает ошибку десериализации, резервную загрузку из БД и восстановление записи."
create_branch "demo/13-cold-cache-db-collapse" "13-cold-cache-db-collapse" "load/k6/13-cold-cache-db-collapse.js" "10 Холодный кэш и отказ Redis" "Акты 4 и 7: холодный кэш" "Очистка Redis возвращает поток чтения в PostgreSQL."
create_branch "demo/14-redis-outage" "14-redis-outage" "load/k6/14-redis-outage.js" "10 Холодный кэш и отказ Redis" "Акт 4: отказ Redis" "Режим fail-open ухудшает задержку, а fail-closed возвращает 503."
create_branch "demo/15-final-reference" "15-final-reference" "load/k6/final-reference-smoke.js" "11 Итоговый дашборд" "Акт 8: итоговая реализация" "Явные TTL, наблюдаемость, ограниченная резервная загрузка, версии префиксов и тесты образуют проверяемую итоговую конфигурацию лаборатории."

git switch main >/dev/null
trap - EXIT INT TERM
printf "Демонстрационные ветки созданы.\n"
