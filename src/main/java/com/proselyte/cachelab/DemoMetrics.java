package com.proselyte.cachelab;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
class DemoMetrics {
    private final MeterRegistry registry;
    private final CacheLabProperties properties;

    DemoMetrics(MeterRegistry registry, CacheLabProperties properties) {
        this.registry = registry;
        this.properties = properties;
    }

    void staleRead(String cacheName, String endpoint) {
        counter("cache_demo_stale_reads", cacheName, "stale", endpoint, null).increment();
    }

    void loaderInvocation(String cacheName, String scenario) {
        counter("cache_demo_cache_loader_invocations", cacheName, "invoked", null, scenario).increment();
    }

    void dbFallback(String cacheName, String mode) {
        counter("cache_demo_db_fallback", cacheName, "fallback", null, mode).increment();
    }

    void negativeCacheHit() {
        counter("cache_demo_negative_cache_hits", "product-by-sku", "hit", "/api/products/by-sku/{sku}", "negative").increment();
    }

    void notFoundAfterCreate() {
        counter("cache_demo_not_found_after_create", "product-by-sku", "stale", "/api/products/by-sku/{sku}", "negative").increment();
    }

    void authMismatch() {
        counter("cache_demo_auth_mismatch", "account-view", "unauthorized-hit", "/api/accounts/{accountId}", "security").increment();
    }

    void deserializationError() {
        counter("cache_demo_deserialization_errors", "product-card", "error", "/api/products/{productId}/card", "serialization").increment();
    }

    void coldCacheRebuild(String cacheName) {
        counter("cache_demo_cold_cache_rebuilds", cacheName, "rebuild", null, "cold-cache").increment();
    }

    void cacheClear() {
        counter("cache_demo_cache_clear", "all", "clear", "/api/admin/cache/clear", "admin").increment();
    }

    void cacheEvictionError(String cacheName) {
        counter("cache_demo_cache_eviction_errors", cacheName, "error", null, "invalidation").increment();
    }

    void invalidationLag(Duration lag) {
        DistributionSummary.builder("cache_demo_cache_invalidation_lag_seconds")
                .tag("cache_name", "product-card")
                .tag("scenario", "invalidation")
                .tag("outcome", "lag")
                .tag("endpoint", "PATCH /api/products/{productId}")
                .tag("instance", properties.instanceId())
                .baseUnit("seconds")
                .register(registry)
                .record(lag.toMillis() / 1000.0);
    }

    void localCacheStaleRead() {
        counter("cache_demo_local_cache_stale_reads", "product-card-local", "stale", "/api/products/{productId}/card", "local-cache").increment();
    }

    void redisOutageFallback(String cacheName, RedisMode mode) {
        counter("cache_demo_redis_outage_fallback", cacheName, "fallback", null, mode.name().toLowerCase()).increment();
    }

    Timer.Sample start() {
        return Timer.start(registry);
    }

    void productCardDbLoad(Timer.Sample sample) {
        sample.stop(Timer.builder("cache_demo_product_card_db_load_duration_seconds")
                .tag("cache_name", "product-card")
                .tag("scenario", "product-card")
                .tag("outcome", "loaded")
                .tag("endpoint", "/api/products/{productId}/card")
                .tag("instance", properties.instanceId())
                .publishPercentileHistogram()
                .register(registry));
    }

    void catalogLoader(Duration duration) {
        Timer.builder("cache_demo_catalog_loader_duration_seconds")
                .tag("cache_name", "catalog-page")
                .tag("scenario", "stampede")
                .tag("outcome", "loaded")
                .tag("endpoint", "/api/catalog/pages/{page}")
                .tag("instance", properties.instanceId())
                .publishPercentileHistogram()
                .register(registry)
                .record(duration.toNanos(), TimeUnit.NANOSECONDS);
    }

    private io.micrometer.core.instrument.Counter counter(
            String name,
            String cacheName,
            String outcome,
            String endpoint,
            String scenario
    ) {
        return registry.counter(
                name,
                "cache_name", cacheName == null ? "none" : cacheName,
                "scenario", scenario == null ? "default" : scenario,
                "outcome", outcome == null ? "unknown" : outcome,
                "endpoint", endpoint == null ? "none" : endpoint,
                "instance", properties.instanceId(),
                "mode", "normal"
        );
    }
}
