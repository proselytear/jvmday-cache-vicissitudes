package com.proselyte.cachelab;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
class DistributedSingleFlight {
    private static final Logger log = LoggerFactory.getLogger(DistributedSingleFlight.class);
    private static final Duration LOCK_TTL = Duration.ofSeconds(15);
    private static final Duration WAIT_TIMEOUT = Duration.ofSeconds(6);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(20);
    private static final DefaultRedisScript<Long> RELEASE_LOCK = new DefaultRedisScript<>(
            """
            if redis.call('GET', KEYS[1]) == ARGV[1] then
              return redis.call('DEL', KEYS[1])
            end
            return 0
            """,
            Long.class
    );

    private final StringRedisTemplate redis;
    private final CacheLabProperties properties;
    private final DemoStateService state;
    private final RedisFailureCircuit circuit;
    private final SingleFlight localSingleFlight;

    DistributedSingleFlight(
            StringRedisTemplate redis,
            CacheLabProperties properties,
            DemoStateService state,
            RedisFailureCircuit circuit,
            SingleFlight localSingleFlight
    ) {
        this.redis = redis;
        this.properties = properties;
        this.state = state;
        this.circuit = circuit;
        this.localSingleFlight = localSingleFlight;
    }

    <T> T execute(String cacheName, String key, Supplier<T> cacheLookup, Callable<T> loader) {
        if (circuit.isOpen()) {
            return executeLocallyOrFail(cacheName, key, loader, null);
        }
        try {
            return executeDistributed(cacheName, key, cacheLookup, loader);
        } catch (RuntimeException ex) {
            if (!RedisFailures.isUnavailable(ex)) {
                throw ex;
            }
            circuit.recordFailure();
            return executeLocallyOrFail(cacheName, key, loader, ex);
        }
    }

    private <T> T executeLocallyOrFail(
            String cacheName,
            String key,
            Callable<T> loader,
            RuntimeException cause
    ) {
        if (state.redisMode() == RedisMode.FAIL_CLOSED) {
            throw new RedisUnavailableException(
                    "Redis coordination failed in fail-closed mode",
                    cause
            );
        }
        if (cause != null) {
            log.warn(
                    "distributed_single_flight_unavailable cacheName={} key={}; using local guard",
                    cacheName,
                    key,
                    cause
            );
        }
        return localSingleFlight.execute(cacheName + ":" + key, loader);
    }

    private <T> T executeDistributed(
            String cacheName,
            String key,
            Supplier<T> cacheLookup,
            Callable<T> loader
    ) {
        String lockKey = lockKey(cacheName, key);
        long deadline = System.nanoTime() + WAIT_TIMEOUT.toNanos();
        while (true) {
            String token = UUID.randomUUID().toString();
            if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(lockKey, token, LOCK_TTL))) {
                try {
                    T cached = cacheLookup.get();
                    return cached != null ? cached : call(loader);
                } finally {
                    release(lockKey, token);
                }
            }

            T cached = cacheLookup.get();
            if (cached != null) {
                return cached;
            }
            if (System.nanoTime() >= deadline) {
                throw new CacheLoadRejectedException("Timed out waiting for cache loader ownership");
            }
            sleep();
        }
    }

    private <T> T call(Callable<T> loader) {
        try {
            return loader.call();
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void release(String lockKey, String token) {
        try {
            redis.execute(RELEASE_LOCK, List.of(lockKey), token);
        } catch (RuntimeException ex) {
            log.warn("distributed_single_flight_release_failed lockKey={}", lockKey, ex);
        }
    }

    private String lockKey(String cacheName, String key) {
        return "cache-lab::"
                + properties.cache().prefixVersion()
                + "::single-flight::"
                + cacheName
                + "::"
                + key;
    }

    private void sleep() {
        try {
            Thread.sleep(POLL_INTERVAL);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for cache loader", ex);
        }
    }

}
