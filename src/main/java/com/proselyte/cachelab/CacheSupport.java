package com.proselyte.cachelab;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Component;

@Component
class CacheSupport {
    private static final Logger log = LoggerFactory.getLogger(CacheSupport.class);
    private static final DefaultRedisScript<Long> VERSION_FENCED_SET = new DefaultRedisScript<>(
            """
            local generation = redis.call('GET', KEYS[1])
            if generation and tonumber(ARGV[1]) < tonumber(generation) then
              return 0
            end
            redis.call('SET', KEYS[2], ARGV[2], 'PX', ARGV[3])
            return 1
            """,
            Long.class
    );
    private static final DefaultRedisScript<Long> ADVANCE_GENERATION = new DefaultRedisScript<>(
            """
            local current = redis.call('GET', KEYS[1])
            if current and tonumber(ARGV[1]) < tonumber(current) then
              return 1
            end
            redis.call('SET', KEYS[1], ARGV[1])
            redis.call('DEL', KEYS[2])
            return 1
            """,
            Long.class
    );

    private final StringRedisTemplate redis;
    private final RedisSerializer<Object> cacheValueSerializer;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final CacheLabProperties properties;
    private final RedisFailureCircuit circuit;

    CacheSupport(
            StringRedisTemplate redis,
            @Qualifier("cacheValueSerializer") RedisSerializer<Object> cacheValueSerializer,
            DemoStateService state,
            DemoMetrics metrics,
            CacheLabProperties properties,
            RedisFailureCircuit circuit
    ) {
        this.redis = redis;
        this.cacheValueSerializer = cacheValueSerializer;
        this.state = state;
        this.metrics = metrics;
        this.properties = properties;
        this.circuit = circuit;
    }

    String redisKey(String cacheName, String key) {
        return "cache-lab::" + properties.cache().prefixVersion() + "::" + cacheName + "::" + key;
    }

    <T> T get(String cacheName, String key, Class<T> type) {
        if (!state.cacheEnabled()) {
            return null;
        }
        if (circuit.isOpen()) {
            return handleOpenGet(cacheName);
        }
        String value;
        try {
            value = redis.opsForValue().get(redisKey(cacheName, key));
        } catch (RuntimeException ex) {
            if (RedisFailures.isUnavailable(ex)) {
                circuit.recordFailure();
                return handleGetFailure(cacheName, ex);
            }
            throw ex;
        }
        if (value == null) {
            return null;
        }
        try {
            Object decoded = cacheValueSerializer.deserialize(value.getBytes(StandardCharsets.UTF_8));
            if (decoded == null) {
                return null;
            }
            if (!type.isInstance(decoded)) {
                throw new IllegalStateException(
                        "Expected " + type.getName() + " but cache contained " + decoded.getClass().getName()
                );
            }
            return type.cast(decoded);
        } catch (RuntimeException ex) {
            throw new CacheDeserializationException(ex);
        }
    }

    String getRaw(String cacheName, String key) {
        if (!state.cacheEnabled()) {
            return null;
        }
        if (circuit.isOpen()) {
            return handleOpenGet(cacheName);
        }
        try {
            return redis.opsForValue().get(redisKey(cacheName, key));
        } catch (RuntimeException ex) {
            if (RedisFailures.isUnavailable(ex)) {
                circuit.recordFailure();
                return handleGetFailure(cacheName, ex);
            }
            throw ex;
        }
    }

    void set(String cacheName, String key, Object value, Duration ttl) {
        if (!state.cacheEnabled()) {
            return;
        }
        if (circuit.isOpen()) {
            handleOpenWrite(cacheName, "put");
            return;
        }
        String serialized = serialize(value);
        try {
            redis.opsForValue().set(redisKey(cacheName, key), serialized, ttl);
        } catch (RuntimeException ex) {
            handleWriteFailure(cacheName, "put", ex);
        }
    }

    void setRaw(String cacheName, String key, String value, Duration ttl) {
        if (!state.cacheEnabled()) {
            return;
        }
        if (circuit.isOpen()) {
            handleOpenWrite(cacheName, "put");
            return;
        }
        try {
            redis.opsForValue().set(redisKey(cacheName, key), value, ttl);
        } catch (RuntimeException ex) {
            handleWriteFailure(cacheName, "put", ex);
        }
    }

    boolean setVersionFenced(
            String cacheName,
            String key,
            Object value,
            long loadedVersion,
            Duration ttl
    ) {
        if (!state.cacheEnabled()) {
            return false;
        }
        try {
            Long stored = redis.execute(
                    VERSION_FENCED_SET,
                    List.of(generationKey(cacheName, key), redisKey(cacheName, key)),
                    Long.toString(loadedVersion),
                    serialize(value),
                    Long.toString(ttl.toMillis())
            );
            boolean accepted = stored != null && stored == 1;
            if (!accepted) {
                metrics.stalePutRejected(cacheName);
            }
            return accepted;
        } catch (RuntimeException ex) {
            handleWriteFailure(cacheName, "put", ex);
            return false;
        }
    }

    void advanceGeneration(String cacheName, String key, long generation) {
        try {
            Long advanced = redis.execute(
                    ADVANCE_GENERATION,
                    List.of(generationKey(cacheName, key), redisKey(cacheName, key)),
                    Long.toString(generation)
            );
            if (advanced == null || advanced != 1) {
                throw new IllegalStateException("Redis generation script returned no success result");
            }
        } catch (RuntimeException ex) {
            metrics.cacheOperationError(cacheName, "evict");
            metrics.cacheEvictionError(cacheName);
            if (RedisFailures.isUnavailable(ex)) {
                circuit.recordFailure();
            }
            throw new CacheEvictionFailedException("Redis generation advance failed", ex);
        }
    }

    void evict(String cacheName, String key) {
        if (!state.cacheEnabled()) {
            return;
        }
        if (state.invalidationFailure()) {
            metrics.cacheOperationError(cacheName, "evict");
            metrics.cacheEvictionError(cacheName);
            throw new CacheEvictionFailedException("Demo invalidation failure is enabled");
        }
        try {
            redis.delete(redisKey(cacheName, key));
        } catch (RuntimeException ex) {
            metrics.cacheOperationError(cacheName, "evict");
            metrics.cacheEvictionError(cacheName);
            if (RedisFailures.isUnavailable(ex)) {
                circuit.recordFailure();
            }
            throw new CacheEvictionFailedException("Redis eviction failed", ex);
        }
    }

    long clearLabKeys() {
        return clearKeys("cache-lab::*", "all");
    }

    long clearCacheKeys(String cacheName) {
        return clearKeys(redisKey(cacheName, "*"), cacheName);
    }

    private long clearKeys(String pattern, String cacheName) {
        long deleted = 0;
        List<String> batch = new ArrayList<>(1000);
        try (Cursor<String> cursor = redis.scan(
                ScanOptions.scanOptions().match(pattern).count(1000).build()
        )) {
            while (cursor.hasNext()) {
                batch.add(cursor.next());
                if (batch.size() == 1000) {
                    deleted += deleteBatch(batch);
                    batch.clear();
                }
            }
            deleted += deleteBatch(batch);
            metrics.cacheClear(cacheName);
            return deleted;
        } catch (RuntimeException ex) {
            metrics.cacheOperationError(cacheName, "clear");
            if (RedisFailures.isUnavailable(ex)) {
                circuit.recordFailure();
            }
            throw new CacheEvictionFailedException("Redis cache clear failed", ex);
        }
    }

    Map<String, Object> localSnapshot(Map<String, ?> localCache) {
        return Map.of("instance", properties.instanceId(), "localEntries", localCache.size(), "keys", localCache.keySet());
    }

    private long deleteBatch(List<String> keys) {
        if (keys.isEmpty()) {
            return 0;
        }
        Long deleted = redis.delete(keys);
        return deleted == null ? 0 : deleted;
    }

    private String serialize(Object value) {
        byte[] bytes = cacheValueSerializer.serialize(value);
        if (bytes == null) {
            throw new IllegalStateException("Cache serializer returned null");
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private String generationKey(String cacheName, String key) {
        return "cache-lab::" + properties.cache().prefixVersion() + "::" + cacheName + "::generation::" + key;
    }

    private <T> T handleGetFailure(String cacheName, RuntimeException ex) {
        if (state.redisMode() == RedisMode.FAIL_CLOSED) {
            throw new RedisUnavailableException("Redis GET failed in fail-closed mode", ex);
        }
        metrics.redisOutageFallback(cacheName, RedisMode.FAIL_OPEN);
        log.warn("redis_unavailable_fail_open cacheName={}", cacheName, ex);
        return null;
    }

    private <T> T handleOpenGet(String cacheName) {
        if (state.redisMode() == RedisMode.FAIL_CLOSED) {
            throw new RedisUnavailableException("Redis circuit is open in fail-closed mode");
        }
        metrics.redisOutageFallback(cacheName, RedisMode.FAIL_OPEN);
        return null;
    }

    private void handleWriteFailure(String cacheName, String operation, RuntimeException ex) {
        if (!RedisFailures.isUnavailable(ex)) {
            throw ex;
        }
        circuit.recordFailure();
        metrics.cacheOperationError(cacheName, operation);
        if (state.redisMode() == RedisMode.FAIL_CLOSED) {
            throw new RedisUnavailableException("Redis " + operation + " failed in fail-closed mode", ex);
        }
        metrics.redisOutageFallback(cacheName, RedisMode.FAIL_OPEN);
        log.warn("redis_unavailable_fail_open cacheName={} operation={}", cacheName, operation, ex);
    }

    private void handleOpenWrite(String cacheName, String operation) {
        metrics.cacheOperationError(cacheName, operation);
        if (state.redisMode() == RedisMode.FAIL_CLOSED) {
            throw new RedisUnavailableException("Redis circuit is open in fail-closed mode");
        }
        metrics.redisOutageFallback(cacheName, RedisMode.FAIL_OPEN);
    }

}

@Component
class SingleFlight {
    private final ConcurrentHashMap<String, CompletableFuture<Object>> inFlight = new ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    <T> T execute(String key, Callable<T> loader) {
        CompletableFuture<Object> created = new CompletableFuture<>();
        CompletableFuture<Object> existing = inFlight.putIfAbsent(key, created);
        if (existing == null) {
            try {
                T value = loader.call();
                created.complete(value);
                return value;
            } catch (RuntimeException ex) {
                created.completeExceptionally(ex);
                throw ex;
            } catch (Exception ex) {
                IllegalStateException wrapped = new IllegalStateException(ex);
                created.completeExceptionally(wrapped);
                throw wrapped;
            } finally {
                inFlight.remove(key, created);
            }
        }
        try {
            return (T) existing.join();
        } catch (CompletionException ex) {
            if (ex.getCause() instanceof RuntimeException cause) {
                throw cause;
            }
            throw ex;
        }
    }
}

class CacheDeserializationException extends RuntimeException {
    CacheDeserializationException(Throwable cause) {
        super(cause);
    }
}

class CacheEvictionFailedException extends RuntimeException {
    CacheEvictionFailedException(String message) {
        super(message);
    }

    CacheEvictionFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}

class RedisUnavailableException extends RuntimeException {
    RedisUnavailableException(String message) {
        super(message);
    }

    RedisUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
