package com.proselyte.cachelab;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
class DemoMetrics {
    private final MeterRegistry registry;
    private final CacheLabProperties properties;

    DemoMetrics(MeterRegistry registry, CacheLabProperties properties) {
        this.registry = registry;
        this.properties = properties;
        registerDashboardCounterBaselines();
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

    void cacheLoadFailure(String cacheName, String outcome) {
        counter("cache_demo_cache_load_failures", cacheName, outcome, null, "controlled-fallback").increment();
    }

    void cacheClear() {
        cacheClear("all");
    }

    void cacheClear(String cacheName) {
        counter("cache_demo_cache_clear", cacheName, "clear", "/api/admin/cache/clear", "admin").increment();
    }

    void cacheEvictionError(String cacheName) {
        counter("cache_demo_cache_eviction_errors", cacheName, "error", null, "invalidation").increment();
    }

    void cacheOperationError(String cacheName, String operation) {
        counter(
                "cache_demo_cache_operation_errors",
                cacheName,
                "error",
                null,
                operation
        ).increment();
    }

    void stalePutRejected(String cacheName) {
        counter(
                "cache_demo_stale_put_rejected",
                cacheName,
                "rejected",
                null,
                "version-fence"
        ).increment();
    }

    void invalidationOutboxEnqueued(String cacheName) {
        counter(
                "cache_demo_invalidation_outbox",
                cacheName,
                "enqueued",
                null,
                "invalidation"
        ).increment();
    }

    void invalidationOutboxProcessed(String cacheName) {
        counter(
                "cache_demo_invalidation_outbox",
                cacheName,
                "processed",
                null,
                "invalidation"
        ).increment();
    }

    void invalidationOutboxRetry(String cacheName) {
        counter(
                "cache_demo_invalidation_outbox",
                cacheName,
                "retry",
                null,
                "invalidation"
        ).increment();
    }

    void dbFallbackDecision(String cacheName, String outcome) {
        counter(
                "cache_demo_db_fallback_decisions",
                cacheName,
                outcome,
                null,
                "controlled-fallback"
        ).increment();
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
        counter(
                "cache_demo_local_cache_stale_reads",
                "product-card-local",
                "stale",
                "/api/admin/demo/check-local-stale/{productId}",
                "local-cache"
        ).increment();
    }

    void redisOutageFallback(String cacheName, RedisMode mode) {
        counter(
                "cache_demo_redis_outage_fallback",
                cacheName,
                "fallback",
                null,
                mode.name().toLowerCase(Locale.ROOT)
        ).increment();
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

    void catalogLoader(Duration duration, String scenario) {
        Timer.builder("cache_demo_catalog_loader_duration_seconds")
                .tag("cache_name", "catalog-page")
                .tag("scenario", scenario)
                .tag("outcome", "loaded")
                .tag("endpoint", !"catalog-page".equals(scenario)
                        ? "/api/catalog/experiments/{mode}/pages/{page}"
                        : "/api/catalog/pages/{page}")
                .tag("instance", properties.instanceId())
                .publishPercentileHistogram()
                .register(registry)
                .record(duration.toNanos(), TimeUnit.NANOSECONDS);
    }

    void dbProbe(Timer.Sample sample) {
        sample.stop(Timer.builder("cache_demo_db_probe_duration_seconds")
                .tag("cache_name", "none")
                .tag("scenario", "hidden-db-degradation")
                .tag("outcome", "completed")
                .tag("endpoint", "/api/admin/demo/db-probe")
                .tag("instance", properties.instanceId())
                .publishPercentileHistogram()
                .register(registry));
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

    private void registerDashboardCounterBaselines() {
        // Нулевой отсчет позволяет increase() учесть первое единичное событие сценария.
        counter("cache_demo_stale_reads", "product-card", "stale",
                "/api/admin/demo/check-stale/{productId}", null);
        counter("cache_demo_stale_put_rejected", "product-card", "rejected",
                null, "version-fence");
        counter("cache_demo_cache_eviction_errors", "product-card", "error",
                null, "invalidation");
        counter("cache_demo_invalidation_outbox", "product-card", "enqueued",
                null, "invalidation");
        counter("cache_demo_invalidation_outbox", "product-card", "processed",
                null, "invalidation");
        counter("cache_demo_invalidation_outbox", "product-card", "retry",
                null, "invalidation");
        counter("cache_demo_deserialization_errors", "product-card", "error",
                "/api/products/{productId}/card", "serialization");
        counter("cache_demo_db_fallback", "product-card", "fallback",
                null, "serialization");
        counter("cache_demo_cold_cache_rebuilds", "product-card", "rebuild",
                null, "cold-cache");
        counter("cache_demo_auth_mismatch", "account-view", "unauthorized-hit",
                "/api/accounts/{accountId}", "security");
        counter("cache_demo_local_cache_stale_reads", "product-card-local", "stale",
                "/api/admin/demo/check-local-stale/{productId}", "local-cache");
        counter("cache_demo_redis_outage_fallback", "product-card", "fallback",
                null, "fail_open");
        counter("cache_demo_cache_operation_errors", "product-card", "error",
                null, "get");
        counter("cache_demo_db_fallback_decisions", "product-card", "bulkhead-rejected",
                null, "controlled-fallback");
        counter("cache_demo_db_fallback_decisions", "product-card", "rate-rejected",
                null, "controlled-fallback");
        counter("cache_demo_db_fallback_decisions", "product-card", "permitted",
                null, "controlled-fallback");
        counter("cache_demo_db_fallback_decisions", "catalog-page", "bulkhead-rejected",
                null, "controlled-fallback");
        counter("cache_demo_db_fallback_decisions", "catalog-page", "rate-rejected",
                null, "controlled-fallback");
        counter("cache_demo_db_fallback_decisions", "catalog-page", "permitted",
                null, "controlled-fallback");
        counter("cache_demo_db_fallback_decisions", "catalog-page", "stale-served",
                null, "controlled-fallback");
        counter("cache_demo_db_fallback_decisions", "catalog-page", "stale-missing",
                null, "controlled-fallback");
        counter("cache_demo_db_fallback_decisions", "catalog-page", "stale-expired",
                null, "controlled-fallback");
        counter("cache_demo_cache_load_failures", "product-card", "bulkhead-rejected",
                null, "controlled-fallback");
        counter("cache_demo_cache_load_failures", "product-card", "rate-rejected",
                null, "controlled-fallback");
        counter("cache_demo_cache_load_failures", "product-card", "loader-error",
                null, "controlled-fallback");
        counter("cache_demo_cache_load_failures", "catalog-page", "bulkhead-rejected",
                null, "controlled-fallback");
        counter("cache_demo_cache_load_failures", "catalog-page", "rate-rejected",
                null, "controlled-fallback");
        counter("cache_demo_cache_load_failures", "catalog-page", "loader-error",
                null, "controlled-fallback");
    }
}

@Component
class DemoPhaseMetrics {
    DemoPhaseMetrics(
            MeterRegistry registry,
            DemoStateService state,
            CacheLabProperties properties
    ) {
        Gauge.builder("cache_demo_phase", state, current -> current.cacheEnabled() ? 1 : 0)
                .description("Talk phase: 0 is BEFORE without cache, 1 is AFTER with cache")
                .tag("instance", properties.instanceId())
                .register(registry);
    }
}
