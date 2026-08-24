package com.proselyte.cachelab;

import static net.logstash.logback.argument.StructuredArguments.kv;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

@Configuration(proxyBeanMethods = false)
class CacheFailureConfiguration implements CachingConfigurer {
    private final CacheFailurePolicy failurePolicy;

    CacheFailureConfiguration(CacheFailurePolicy failurePolicy) {
        this.failurePolicy = failurePolicy;
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return failurePolicy;
    }
}

@Component
class CacheFailurePolicy implements CacheErrorHandler {
    private static final Logger log = LoggerFactory.getLogger(CacheFailurePolicy.class);

    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final CacheRepairQueue repairs;
    private final CacheFailureContext failureContext;
    private final RedisFailureCircuit circuit;

    CacheFailurePolicy(
            DemoStateService state,
            DemoMetrics metrics,
            CacheRepairQueue repairs,
            CacheFailureContext failureContext,
            RedisFailureCircuit circuit
    ) {
        this.state = state;
        this.metrics = metrics;
        this.repairs = repairs;
        this.failureContext = failureContext;
        this.circuit = circuit;
    }

    @Override
    public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
        metrics.cacheOperationError(cache.getName(), "get");
        boolean serializationFailure = isSerializationFailure(exception);
        if (serializationFailure) {
            metrics.deserializationError();
            metrics.dbFallback(cache.getName(), "serialization");
        } else if (RedisFailures.isUnavailable(exception)) {
            circuit.recordFailure();
        } else {
            throw exception;
        }
        if (!serializationFailure && state.redisMode() == RedisMode.FAIL_CLOSED) {
            throw new RedisUnavailableException("Redis GET failed in fail-closed mode", exception);
        }
        if (ProductCardCacheService.PRODUCT_CARD.equals(cache.getName())) {
            failureContext.markGetFailure(cache.getName());
        }
        if (!serializationFailure) {
            metrics.redisOutageFallback(cache.getName(), RedisMode.FAIL_OPEN);
        }
        log.warn(
                "cache_get_failed_open {} {} {}",
                kv("event", "cache_get_failed_open"),
                kv("cacheName", cache.getName()),
                kv("cacheKey", String.valueOf(key)),
                exception
        );
    }

    @Override
    public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
        metrics.cacheOperationError(cache.getName(), "put");
        if (!RedisFailures.isUnavailable(exception)) {
            throw exception;
        }
        circuit.recordFailure();
        if (state.redisMode() == RedisMode.FAIL_CLOSED) {
            throw new RedisUnavailableException("Redis PUT failed in fail-closed mode", exception);
        }
        metrics.redisOutageFallback(cache.getName(), RedisMode.FAIL_OPEN);
        log.warn(
                "cache_put_failed_open {} {} {}",
                kv("event", "cache_put_failed_open"),
                kv("cacheName", cache.getName()),
                kv("cacheKey", String.valueOf(key)),
                exception
        );
    }

    @Override
    public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
        metrics.cacheOperationError(cache.getName(), "evict");
        metrics.cacheEvictionError(cache.getName());
        repairs.store("evict", cache.getName(), String.valueOf(key), exception);
        if (RedisFailures.isUnavailable(exception)) {
            circuit.recordFailure();
        }
        log.warn(
                "cache_evict_failed {} {} {}",
                kv("event", "cache_evict_failed"),
                kv("cacheName", cache.getName()),
                kv("cacheKey", String.valueOf(key)),
                exception
        );
    }

    @Override
    public void handleCacheClearError(RuntimeException exception, Cache cache) {
        metrics.cacheOperationError(cache.getName(), "clear");
        repairs.store("clear", cache.getName(), "*", exception);
        if (RedisFailures.isUnavailable(exception)) {
            circuit.recordFailure();
        }
        log.warn(
                "cache_clear_failed {} {}",
                kv("event", "cache_clear_failed"),
                kv("cacheName", cache.getName()),
                exception
        );
    }

    private boolean isSerializationFailure(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            String type = current.getClass().getName();
            if (type.contains("Serialization") || type.contains("JsonProcessing")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}

@Component
class CacheFailureContext {
    private final ThreadLocal<Set<String>> failedGets = ThreadLocal.withInitial(HashSet::new);

    void markGetFailure(String cacheName) {
        failedGets.get().add(cacheName);
    }

    boolean consumeGetFailure(String cacheName) {
        Set<String> cacheNames = failedGets.get();
        boolean present = cacheNames.remove(cacheName);
        if (cacheNames.isEmpty()) {
            failedGets.remove();
        }
        return present;
    }
}

@Component
class CacheRepairQueue {
    private static final int MAX_ENTRIES = 1000;

    private final ConcurrentLinkedDeque<CacheRepair> entries = new ConcurrentLinkedDeque<>();

    void store(String operation, String cacheName, String key, Throwable error) {
        entries.addFirst(new CacheRepair(
                Instant.now(),
                operation,
                cacheName,
                key,
                error.getClass().getSimpleName(),
                error.getMessage()
        ));
        while (entries.size() > MAX_ENTRIES) {
            entries.pollLast();
        }
    }

    List<CacheRepair> snapshot() {
        return List.copyOf(entries);
    }

    void clear() {
        entries.clear();
    }

    record CacheRepair(
            Instant recordedAt,
            String operation,
            String cacheName,
            String key,
            String errorType,
            String message
    ) {
    }
}
