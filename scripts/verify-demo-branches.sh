#!/usr/bin/env sh
set -eu

if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  printf "Команда должна выполняться внутри Git-репозитория.\n" >&2
  exit 1
fi

if [ -n "$(git status --porcelain)" ]; then
  printf "Сначала зафиксируйте изменения: ветки проверяются относительно чистой main.\n" >&2
  exit 1
fi

main_commit="$(git rev-parse --verify main)"
failed=0

verify_branch() {
  branch="$1"
  scenario="$2"

  if ! git rev-parse --verify "$branch" >/dev/null 2>&1; then
    printf "Нет ветки %s\n" "$branch" >&2
    failed=1
    return
  fi
  if ! git merge-base --is-ancestor "$main_commit" "$branch"; then
    printf "Ветка %s не основана на текущей main.\n" "$branch" >&2
    failed=1
  fi
  if [ "$(git rev-list --count "${main_commit}..${branch}")" -ne 1 ]; then
    printf "Ветка %s должна содержать ровно один сценарный коммит поверх main.\n" "$branch" >&2
    failed=1
  fi
  changed_files="$(git diff --name-only "${main_commit}...${branch}")"
  expected_files="$(printf '%s\n' docs/BRANCH.md src/main/resources/application.yml)"
  if [ "$changed_files" != "$expected_files" ]; then
    printf "Ветка %s изменяет неожиданные файлы:\n%s\n" "$branch" "$changed_files" >&2
    failed=1
  fi
  if ! git show "${branch}:src/main/resources/application.yml" \
      | grep -F "default-scenario: \${DEMO_SCENARIO:$scenario}" >/dev/null; then
    printf "В ветке %s неверный сценарий по умолчанию.\n" "$branch" >&2
    failed=1
  fi
  if ! git show "${branch}:docs/BRANCH.md" | grep -F "$scenario" >/dev/null; then
    printf "В ветке %s нет корректного docs/BRANCH.md.\n" "$branch" >&2
    failed=1
  fi
}

verify_branch demo/00-baseline-no-cache 00-baseline-no-cache
verify_branch demo/01-cacheable-happy-path 01-cacheable-happy-path
verify_branch demo/02-warm-vs-cold-cache 02-warm-vs-cold-cache
verify_branch demo/03-stale-data-bug 03-stale-data-bug
verify_branch demo/04-stale-data-fixed 04-stale-data-fixed
verify_branch demo/05-cache-aside-failure 05-cache-aside-failure
verify_branch demo/06-negative-caching-bug 06-negative-caching-bug
verify_branch demo/07-cache-key-security-bug 07-cache-key-security-bug
verify_branch demo/08-cache-key-safe-cardinality-tradeoff 08-cache-key-safe-cardinality-tradeoff
verify_branch demo/09-cache-stampede-bug 09-cache-stampede-bug
verify_branch demo/10-cache-stampede-protected 10-cache-stampede-protected
verify_branch demo/11-local-cache-caffeine-bug 11-local-cache-caffeine-bug
verify_branch demo/12-serialization-release-bug 12-serialization-release-bug
verify_branch demo/13-cold-cache-db-collapse 13-cold-cache-db-collapse
verify_branch demo/14-redis-outage 14-redis-outage
verify_branch demo/15-final-reference 15-final-reference

if [ "$failed" -ne 0 ]; then
  exit 1
fi

printf "Все демонстрационные ветки основаны на текущей main и содержат верные сценарии.\n"
