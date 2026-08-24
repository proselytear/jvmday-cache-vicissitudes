# Демонстрационные ветки

Сценарные ветки создаются от зафиксированной `main`. Каждая ветка меняет только сценарий по умолчанию в `application.yml` и собственный `docs/BRANCH.md`.

Это точки входа в поведение лаборатории, а не история поэтапной разработки. Дополнительные сценарии `demo-cache-race`, `demo-stampede-matrix` и `demo-db-degradation` запускаются с `main` и не имеют отдельных веток.

| Ветка | Сценарий | k6 |
| --- | --- | --- |
| `demo/00-baseline-no-cache` | без кэша | `00-baseline-no-cache.js` |
| `demo/01-cacheable-happy-path` | прогретый Redis | `01-cacheable-happy-path.js` |
| `demo/02-warm-vs-cold-cache` | прогретый и холодный кэш | `02-warm-vs-cold-cache.js` |
| `demo/03-stale-data-bug` | устаревшее чтение | `03-stale-data-bug.js` |
| `demo/04-stale-data-fixed` | инвалидация после изменения | `04-stale-data-fixed.js` |
| `demo/05-cache-aside-failure` | сбой инвалидации | `05-cache-aside-failure.js` |
| `demo/06-negative-caching-bug` | ложный 404 | `06-negative-caching.js` |
| `demo/07-cache-key-security-bug` | обход авторизации | `07-cache-key-security-bug.js` |
| `demo/08-cache-key-safe-cardinality-tradeoff` | авторизация до кэша | `08-cache-key-safe.js` |
| `demo/09-cache-stampede-bug` | лавина загрузчиков | `09-cache-stampede-bug.js` |
| `demo/10-cache-stampede-protected` | ограниченная загрузка | `10-cache-stampede-protected.js` |
| `demo/11-local-cache-caffeine-bug` | расхождение локальных кэшей | `11-local-cache-two-pods.js` |
| `demo/12-serialization-release-bug` | старый формат данных | `12-serialization-release-bug.js` |
| `demo/13-cold-cache-db-collapse` | холодный кэш | `13-cold-cache-db-collapse.js` |
| `demo/14-redis-outage` | отказ Redis | `14-redis-outage.js` |
| `demo/15-final-reference` | итоговая конфигурация | `final-reference-smoke.js` |

После итогового коммита:

```sh
RECREATE_DEMO_BRANCHES=1 make branches
make verify-branches
```

Пересоздание удаляет существующие локальные ветки `demo/*`. Перед командой рабочее дерево должно быть чистым. Скрипт не инициализирует Git, не добавляет посторонние файлы и не создает исходный коммит.
