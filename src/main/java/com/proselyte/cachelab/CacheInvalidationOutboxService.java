package com.proselyte.cachelab;

import static net.logstash.logback.argument.StructuredArguments.kv;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class CacheInvalidationOutboxService {
    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationOutboxService.class);

    private final JdbcTemplate jdbc;
    private final CacheSupport cache;
    private final CacheRepairQueue repairs;
    private final DemoMetrics metrics;

    CacheInvalidationOutboxService(
            JdbcTemplate jdbc,
            CacheSupport cache,
            CacheRepairQueue repairs,
            DemoMetrics metrics
    ) {
        this.jdbc = jdbc;
        this.cache = cache;
        this.repairs = repairs;
        this.metrics = metrics;
    }

    UUID enqueueProductCard(UUID productId, long generation, boolean versionFenceEnabled) {
        return enqueue(
                ProductCardCacheService.PRODUCT_CARD,
                productId.toString(),
                versionFenceEnabled ? generation : null
        );
    }

    UUID enqueue(String cacheName, String key, Long generation) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                insert into cache_invalidation_outbox
                    (id, cache_name, cache_key, generation, created_at, attempts)
                values (?, ?, ?, ?, ?, 0)
                """,
                id,
                cacheName,
                key,
                generation,
                Timestamp.from(Instant.now())
        );
        metrics.invalidationOutboxEnqueued(cacheName);
        return id;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean processNow(UUID id) {
        List<OutboxItem> rows = jdbc.query(
                """
                select id, cache_name, cache_key, generation
                from cache_invalidation_outbox
                where id = ? and processed_at is null
                for update
                """,
                this::map,
                id
        );
        return !rows.isEmpty() && rows.stream().allMatch(this::process);
    }

    @Transactional
    public void retryPending() {
        List<OutboxItem> rows = jdbc.query(
                """
                select id, cache_name, cache_key, generation
                from cache_invalidation_outbox
                where processed_at is null
                order by created_at
                limit 100
                for update skip locked
                """,
                this::map
        );
        rows.forEach(this::process);
    }

    long pendingCount() {
        Long count = jdbc.queryForObject(
                "select count(*) from cache_invalidation_outbox where processed_at is null",
                Long.class
        );
        return count == null ? 0 : count;
    }

    void clear() {
        jdbc.update("delete from cache_invalidation_outbox");
    }

    private boolean process(OutboxItem item) {
        try {
            if (item.generation() != null) {
                cache.advanceGeneration(item.cacheName(), item.cacheKey(), item.generation());
            }
            cache.evict(item.cacheName(), item.cacheKey());
            jdbc.update(
                    """
                    update cache_invalidation_outbox
                    set processed_at = ?, attempts = attempts + 1, last_error = null
                    where id = ?
                    """,
                    Timestamp.from(Instant.now()),
                    item.id()
            );
            metrics.invalidationOutboxProcessed(item.cacheName());
            return true;
        } catch (RuntimeException ex) {
            jdbc.update(
                    """
                    update cache_invalidation_outbox
                    set attempts = attempts + 1, last_error = ?
                    where id = ?
                    """,
                    abbreviate(ex.toString()),
                    item.id()
            );
            repairs.store("evict", item.cacheName(), item.cacheKey(), ex);
            metrics.invalidationOutboxRetry(item.cacheName());
            log.warn(
                    "cache_invalidation_outbox_retry {} {} {} {}",
                    kv("event", "cache_invalidation_outbox_retry"),
                    kv("cacheName", item.cacheName()),
                    kv("cacheKey", item.cacheKey()),
                    kv("outboxId", item.id()),
                    ex
            );
            return false;
        }
    }

    private OutboxItem map(ResultSet resultSet, int rowNumber) throws SQLException {
        long generation = resultSet.getLong("generation");
        boolean generationWasNull = resultSet.wasNull();
        return new OutboxItem(
                resultSet.getObject("id", UUID.class),
                resultSet.getString("cache_name"),
                resultSet.getString("cache_key"),
                generationWasNull ? null : generation
        );
    }

    private String abbreviate(String value) {
        return value.length() <= 2000 ? value : value.substring(0, 2000);
    }

    private record OutboxItem(UUID id, String cacheName, String cacheKey, Long generation) {
    }
}

@Component
@ConditionalOnProperty(
        name = "cache-lab.invalidation.retry-enabled",
        havingValue = "true",
        matchIfMissing = true
)
class CacheInvalidationOutboxScheduler {
    private final CacheInvalidationOutboxService outbox;

    CacheInvalidationOutboxScheduler(CacheInvalidationOutboxService outbox) {
        this.outbox = outbox;
    }

    @Scheduled(fixedDelayString = "${cache-lab.invalidation.retry-delay:2s}")
    void retryPending() {
        outbox.retryPending();
    }
}
