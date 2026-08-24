package com.proselyte.cachelab;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.ConnectException;
import java.net.SocketException;
import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.interceptor.CacheOperationInvocationContext;
import org.springframework.cache.interceptor.CacheResolver;
import org.springframework.cache.support.NoOpCache;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.stereotype.Component;

@Component
class RedisFailureCircuit {
    private static final Duration OPEN_DURATION = Duration.ofSeconds(5);

    private final AtomicLong openUntilEpochMillis = new AtomicLong();

    RedisFailureCircuit(MeterRegistry registry, CacheLabProperties properties) {
        Gauge.builder("cache_demo_redis_circuit_open", this, circuit -> circuit.isOpen() ? 1 : 0)
                .description("Redis failure circuit state: 1 is open, 0 is closed")
                .tag("instance", properties.instanceId())
                .register(registry);
    }

    boolean isOpen() {
        return System.currentTimeMillis() < openUntilEpochMillis.get();
    }

    void recordFailure() {
        openUntilEpochMillis.set(System.currentTimeMillis() + OPEN_DURATION.toMillis());
    }
}

@Component("redisCircuitCacheResolver")
class RedisCircuitCacheResolver implements CacheResolver {
    private final CacheManager cacheManager;
    private final RedisFailureCircuit circuit;
    private final CacheFailureContext failureContext;
    private final DemoStateService state;

    RedisCircuitCacheResolver(
            @Qualifier("cacheManager") CacheManager cacheManager,
            RedisFailureCircuit circuit,
            CacheFailureContext failureContext,
            DemoStateService state
    ) {
        this.cacheManager = cacheManager;
        this.circuit = circuit;
        this.failureContext = failureContext;
        this.state = state;
    }

    @Override
    public Collection<? extends Cache> resolveCaches(
            CacheOperationInvocationContext<?> context
    ) {
        Collection<String> cacheNames = context.getOperation().getCacheNames();
        if (circuit.isOpen()) {
            if (state.redisMode() == RedisMode.FAIL_CLOSED) {
                throw new RedisUnavailableException("Redis circuit is open in fail-closed mode");
            }
            cacheNames.forEach(failureContext::markGetFailure);
            return cacheNames.stream().map(NoOpCache::new).toList();
        }
        return cacheNames.stream().map(this::requiredCache).toList();
    }

    private Cache requiredCache(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            throw new IllegalStateException("Unknown cache: " + cacheName);
        }
        return cache;
    }
}

final class RedisFailures {
    private RedisFailures() {
    }

    static boolean isUnavailable(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof DataAccessResourceFailureException
                    || current instanceof QueryTimeoutException
                    || current instanceof ConnectException
                    || current instanceof SocketException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
