# Cache Vicissitudes Lab

Лаборатория для доклада «Превратности кэша: как Redis спасает latency и тихо ломает корректность в сервисах».

Проект воспроизводит путь доклада: чтение без кэша, выигрыш от Redis, устаревшие данные, ошибки инвалидации, негативное кэширование, нарушение авторизации, лавину запросов после истечения TTL, отказ Redis, несовместимость формата данных, расхождение локальных кэшей и скрытую деградацию БД.

Основной сервис написан на Java 25 и Spring Boot 4. Для сценариев используются PostgreSQL, Redis, Caffeine и k6. Метрики, журналы и трассировки поступают через Alloy в Mimir, Loki и Tempo, а Grafana загружает готовые дашборды при старте.

## Требования

- Docker с поддержкой `docker compose`
- `make`
- `curl`
- `jq`
- JDK не требуется для запуска контейнеров; для `make verify` вне контейнеров нужен JDK 25

Все опубликованные порты привязаны к `127.0.0.1`. Управляющие HTTP-точки не предназначены для удаленного доступа.

## Быстрый запуск

```sh
cp .env.example .env
make up
make smoke
make print-links
```

`make up` запускает один экземпляр приложения. Этот режим подходит для разработки и ручных запросов.

Для сценария доклада нужен общий стек с двумя экземплярами приложения:

```sh
make talk-up
make smoke
```

Команды ждут готовности приложений и сервисов наблюдаемости. При смене топологии Compose удаляет контейнеры от предыдущего режима, поэтому метрики не смешиваются между одним и двумя экземплярами.

Адреса по умолчанию:

- приложение: <http://localhost:8080>
- app-a: <http://localhost:8081>
- app-b: <http://localhost:8082>
- Grafana: <http://localhost:3000>
- Prometheus-метрики: <http://localhost:8080/actuator/prometheus>

Логин и пароль Grafana задаются через `GRAFANA_ADMIN_USER` и `GRAFANA_ADMIN_PASSWORD`. Значения по умолчанию: `admin` / `admin`.

Если локальные порты заняты, измените только переменные `HOST_*` в `.env`. Внутренние адреса контейнеров менять не нужно.

## Основные команды

```sh
make help             # краткая справка
make verify           # Compose, дашборды, shell-сценарии и тесты Java
make talk-up          # стек доклада с app-a и app-b
make smoke            # проверка работающего API и файлов дашбордов
make demo-performance # единый график ДО и ПОСЛЕ
make demo-metrics     # данные для итогового дашборда
make demo-sweep       # последовательный запуск сценариев 00..15
make down             # остановка стека
```

Каждая команда `make demo-*` сама поднимает двухэкземплярную топологию, если запуск выполняется отдельно. k6 передает состояние сценария обоим приложениям.

## Порядок демонстрации

```sh
make demo-performance
make demo-03
make demo-04
make demo-05
make demo-cache-race
make demo-06
make demo-07
make demo-08
make demo-stampede
make demo-stampede-protected
make demo-stampede-matrix
make demo-cold-cache
make demo-outage
make demo-release
make demo-11
make demo-db-degradation
make demo-15
make demo-metrics
```

Точный порядок слайдов, команд и ожидаемых признаков приведен в [docs/DEMO_SCRIPT.md](docs/DEMO_SCRIPT.md). Соответствие текущей презентации коду описано в [docs/PRESENTATION_TRACEABILITY.md](docs/PRESENTATION_TRACEABILITY.md).

## HTTP-точки

Основной поток:

- `GET /api/products/{productId}/card`
- `PATCH /api/products/{productId}`
- `POST /api/products`
- `GET /api/products/by-sku/{sku}`
- `GET /api/catalog/pages/{page}`
- `GET /api/accounts/{accountId}`

Управление лабораторией:

- `POST /api/admin/demo/reset`
- `POST /api/admin/demo/seed`
- `POST /api/admin/demo/scenario/{scenario}`
- `POST /api/admin/demo/db-delay?scenario=product-card&ms=100`
- `GET /api/admin/demo/db-probe`
- `POST /api/admin/cache/warm`
- `POST /api/admin/cache/clear`
- `POST /api/admin/demo/redis-mode?mode=fail-open`
- `POST /api/admin/demo/invalidation-failure?enabled=true`
- `POST /api/admin/demo/cache-aside-race?versionFence=true`
- `GET /api/admin/demo/state`
- `GET /api/admin/demo/outbox`

Известные идентификаторы:

- товар: `00000000-0000-0000-0000-000000000001`
- учетная запись: `11111111-1111-1111-1111-111111111111`

Для запросов к учетной записи нужны заголовки `X-User-Id`, `X-Tenant-Id` и `X-Role`. Рабочий пример: `user-a`, `tenant-1`, `MANAGER`.

## Ветки сценариев

Ветки `demo/00-*` ... `demo/15-*` выбирают сценарий по умолчанию и содержат собственный `docs/BRANCH.md`. Это точки входа в сценарии, а не история пошагового написания системы.

После фиксации итоговой `main` ветки пересоздаются явно:

```sh
RECREATE_DEMO_BRANCHES=1 make branches
make verify-branches
```

Первая команда удаляет существующие локальные `demo/*` и создает их от текущей `main`. Не запускайте ее, если в этих ветках есть несохраненные изменения. Для уже опубликованных веток потребуется осознанное обновление удаленных ссылок.

## Границы лаборатории

Реализованы реальные отказные сценарии, проверяемые кодом, k6 и метриками. Диаграммы blue-green, Pub/Sub и фонового refresh-ahead в презентации остаются архитектурными вариантами: лаборатория не выполняет переключение blue-green трафика, не распространяет инвалидацию через Pub/Sub и не запускает фоновое обновление кэша.

Проект не является производственным шаблоном. В нем намеренно открыты локальные управляющие HTTP-точки и присутствуют режимы с ошибочным поведением. Перед переносом решений в рабочую систему используйте контракт из [docs/CACHE_CONTRACT.md](docs/CACHE_CONTRACT.md), а не отдельный демонстрационный сценарий.

## Документы

- [Архитектура](docs/ARCHITECTURE.md)
- [Сценарий демонстрации](docs/DEMO_SCRIPT.md)
- [Дашборды и слайды](docs/DASHBOARDS.md)
- [Метрики](docs/METRICS.md)
- [Наблюдаемость](docs/OBSERVABILITY.md)
- [Контракт кэша](docs/CACHE_CONTRACT.md)
- [План действий при сбоях](docs/INCIDENT_PLAYBOOK.md)
- [Демонстрационные ветки](docs/BRANCHES.md)
