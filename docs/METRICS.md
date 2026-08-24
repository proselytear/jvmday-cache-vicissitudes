# Метрики

Alloy собирает метрики приложения, redis_exporter и postgres_exporter и записывает их в Mimir.

## Сопоставление со слайдами

| Понятие в докладе | Метрика лаборатории | Примечание |
| --- | --- | --- |
| `cache.hit` | `cache_gets_total{result="hit"}` | счетчик Spring Cache |
| `cache.miss` | `cache_gets_total{result="miss"}` | счетчик Spring Cache |
| `cache.put` | `cache_puts_total` | успешная запись через инструментированный CacheManager |
| `cache.eviction` | `cache_removals_total` | прикладное удаление записи |
| `cache.load.duration` | `cache_demo_product_card_db_load_duration_seconds`, `cache_demo_catalog_loader_duration_seconds` | длительность загрузчика |
| `cache.load.failures` | `cache_demo_cache_load_failures_total` | `bulkhead-rejected`, `rate-rejected` или `loader-error` |
| `cache.stale.served` | `cache_demo_db_fallback_decisions_total{outcome="stale-served"}` | последнее успешное значение каталога до 60 с; воспроизводится через `make demo-stale-fallback` |
| `cache.refresh.failures` | отсутствует | refresh-ahead в лаборатории не реализован |
| `cache.deserialization.errors` | `cache_demo_deserialization_errors_total` | несовместимый объект в Redis |
| `cache.db.fallback` | `cache_demo_db_fallback_total`, `cache_demo_redis_outage_fallback_total` | причина видна в метках |
| `hikaricp.connections.pending` | `hikaricp_connections_pending` | ожидание соединения с БД |
| `http.server.requests p95/p99` | `http_server_requests_seconds_bucket` | квантили вычисляются PromQL |
| `redis evicted_keys` | `redis_evicted_keys_total` | вытеснение из-за памяти |
| `redis expired_keys` | `redis_expired_keys_total` | удаление по TTL |

Ошибки инвалидации не называются ошибками фонового обновления. Для них используются `cache_demo_cache_eviction_errors_total` и `cache_demo_invalidation_outbox_total{outcome="retry"}`.

## Метрики сценариев

| Метрика | Значение |
| --- | --- |
| `cache_demo_phase` | 0 в фазе ДО, 1 в фазе ПОСЛЕ |
| `cache_demo_cache_loader_invocations_total` | число фактических запусков загрузчика |
| `cache_demo_stale_reads_total` | подтвержденное отставание версии кэша |
| `cache_demo_cache_invalidation_lag_seconds` | задержка от изменения до успешного удаления |
| `cache_demo_stale_put_rejected_total` | устаревшая запись, отклоненная барьером версий |
| `cache_demo_cache_operation_errors_total` | ошибки GET, PUT, EVICT и CLEAR |
| `cache_demo_negative_cache_hits_total` | попадание в маркер `NOT_FOUND` |
| `cache_demo_not_found_after_create_total` | ложный 404 после создания |
| `cache_demo_auth_mismatch_total` | выдача кэшированного ответа без подходящего права |
| `cache_demo_local_cache_stale_reads_total` | устаревшее значение Caffeine, подтвержденное проверкой |
| `cache_demo_cold_cache_rebuilds_total` | загрузки только в сценарии холодного кэша |
| `cache_demo_db_probe_duration_seconds` | прямая задержка PostgreSQL в обход кэша |
| `cache_demo_db_fallback_decisions_total` | разрешение, отказ по частоте, отказ по параллелизму или устаревший ответ |
| `cache_demo_redis_circuit_open` | 1, пока автоматический выключатель Redis открыт |

`cache_demo_cold_cache_rebuilds_total` намеренно не растет в исходном режиме без кэша. Иначе сравнение ДО и холодного старта смешивало бы разные причины обращений к БД.
