package com.proselyte.cachelab;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
class CacheSupport {
    private static final Logger log = LoggerFactory.getLogger(CacheSupport.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final CacheLabProperties properties;

    CacheSupport(
            StringRedisTemplate redis,
            ObjectMapper objectMapper,
            DemoStateService state,
            DemoMetrics metrics,
            CacheLabProperties properties
    ) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.state = state;
        this.metrics = metrics;
        this.properties = properties;
    }

    String redisKey(String cacheName, String key) {
        return "cache-lab::" + properties.cache().prefixVersion() + "::" + cacheName + "::" + key;
    }

    <T> T get(String cacheName, String key, Class<T> type) {
        if (!state.cacheEnabled()) {
            return null;
        }
        if (state.redisMode() == RedisMode.FAIL_CLOSED) {
            throw new RedisUnavailableException("Redis is configured fail-closed for demo");
        }
        if (state.redisMode() == RedisMode.FAIL_OPEN) {
            metrics.redisOutageFallback(cacheName, state.redisMode());
            return null;
        }
        try {
            String value = redis.opsForValue().get(redisKey(cacheName, key));
            if (value == null) {
                return null;
            }
            return objectMapper.readValue(value, type);
        } catch (JsonProcessingException ex) {
            throw new CacheDeserializationException(ex);
        } catch (RedisConnectionFailureException ex) {
            metrics.redisOutageFallback(cacheName, RedisMode.FAIL_OPEN);
            log.warn("redis_unavailable_fail_open cacheName={}", cacheName, ex);
            return null;
        }
    }

    String getRaw(String cacheName, String key) {
        return redis.opsForValue().get(redisKey(cacheName, key));
    }

    void set(String cacheName, String key, Object value, Duration ttl) {
        if (!state.cacheEnabled() || state.redisMode() != RedisMode.NORMAL) {
            return;
        }
        try {
            redis.opsForValue().set(redisKey(cacheName, key), objectMapper.writeValueAsString(value), ttl);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        } catch (RedisConnectionFailureException ex) {
            metrics.redisOutageFallback(cacheName, RedisMode.FAIL_OPEN);
        }
    }

    void setRaw(String cacheName, String key, String value, Duration ttl) {
        if (!state.cacheEnabled() || state.redisMode() != RedisMode.NORMAL) {
            return;
        }
        redis.opsForValue().set(redisKey(cacheName, key), value, ttl);
    }

    void evict(String cacheName, String key) {
        if (!state.cacheEnabled()) {
            return;
        }
        if (state.invalidationFailure()) {
            metrics.cacheEvictionError(cacheName);
            throw new CacheEvictionFailedException("Demo invalidation failure is enabled");
        }
        redis.delete(redisKey(cacheName, key));
    }

    void evictBestEffort(String cacheName, String key) {
        try {
            evict(cacheName, key);
        } catch (RuntimeException ignored) {
            metrics.cacheEvictionError(cacheName);
        }
    }

    long clearLabKeys() {
        Set<String> keys = redis.keys("cache-lab::*");
        if (keys == null || keys.isEmpty()) {
            metrics.cacheClear();
            return 0;
        }
        long deleted = redis.delete(keys);
        metrics.cacheClear();
        return deleted;
    }

    Map<String, Object> localSnapshot(Map<String, ?> localCache) {
        return Map.of("instance", properties.instanceId(), "localEntries", localCache.size(), "keys", localCache.keySet());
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
            } catch (Exception ex) {
                created.completeExceptionally(ex);
                throw new IllegalStateException(ex);
            } finally {
                inFlight.remove(key, created);
            }
        }
        try {
            return (T) existing.join();
        } catch (RuntimeException ex) {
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
}

class RedisUnavailableException extends RuntimeException {
    RedisUnavailableException(String message) {
        super(message);
    }
}
