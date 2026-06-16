package com.proselyte.cachelab;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;

@Service
class DemoStateService {
    static final UUID KNOWN_PRODUCT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    static final UUID KNOWN_ACCOUNT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private final CacheLabProperties properties;
    private final AtomicReference<String> scenario = new AtomicReference<>();
    private final AtomicBoolean cacheEnabled = new AtomicBoolean(true);
    private final AtomicBoolean evictOnProductUpdate = new AtomicBoolean(true);
    private final AtomicBoolean invalidationFailure = new AtomicBoolean(false);
    private final AtomicBoolean negativeCachingEnabled = new AtomicBoolean(true);
    private final AtomicReference<SecurityMode> securityMode = new AtomicReference<>(SecurityMode.SAFE_AUTH_BEFORE_CACHE);
    private final AtomicBoolean stampedeProtection = new AtomicBoolean(true);
    private final AtomicBoolean localCacheEnabled = new AtomicBoolean(false);
    private final AtomicReference<RedisMode> redisMode = new AtomicReference<>(RedisMode.NORMAL);
    private final AtomicReference<String> serializationReader = new AtomicReference<>("v2");
    private volatile long productCardDbDelayMs;
    private volatile long catalogPageDbDelayMs;
    private volatile long accountDbDelayMs;

    DemoStateService(CacheLabProperties properties) {
        this.properties = properties;
        this.scenario.set(properties.demo().defaultScenario());
        this.productCardDbDelayMs = properties.demo().productCardDbDelayMs();
        this.catalogPageDbDelayMs = properties.demo().catalogPageDbDelayMs();
        this.accountDbDelayMs = properties.demo().accountDbDelayMs();
        applyScenario(properties.demo().defaultScenario());
    }

    void reset() {
        applyScenario(properties.demo().defaultScenario());
        productCardDbDelayMs = properties.demo().productCardDbDelayMs();
        catalogPageDbDelayMs = properties.demo().catalogPageDbDelayMs();
        accountDbDelayMs = properties.demo().accountDbDelayMs();
    }

    void applyScenario(String requestedScenario) {
        String normalized = requestedScenario.toLowerCase(Locale.ROOT);
        scenario.set(normalized);
        cacheEnabled.set(true);
        evictOnProductUpdate.set(true);
        invalidationFailure.set(false);
        negativeCachingEnabled.set(true);
        securityMode.set(SecurityMode.SAFE_AUTH_BEFORE_CACHE);
        stampedeProtection.set(true);
        localCacheEnabled.set(false);
        redisMode.set(RedisMode.NORMAL);
        serializationReader.set("v2");

        switch (normalized) {
            case "baseline", "00-baseline-no-cache" -> cacheEnabled.set(false);
            case "cacheable", "01-cacheable-happy-path", "warm-cold", "02-warm-vs-cold-cache" -> {
            }
            case "stale-bug", "03-stale-data-bug" -> evictOnProductUpdate.set(false);
            case "stale-fixed", "04-stale-data-fixed" -> evictOnProductUpdate.set(true);
            case "cache-aside-failure", "05-cache-aside-failure" -> invalidationFailure.set(true);
            case "negative", "06-negative-caching-bug" -> negativeCachingEnabled.set(true);
            case "security-bug", "07-cache-key-security-bug" -> securityMode.set(SecurityMode.BUGGY_ACCOUNT_ID_KEY);
            case "security-safe", "08-cache-key-safe-cardinality-tradeoff" -> securityMode.set(SecurityMode.SAFE_AUTH_BEFORE_CACHE);
            case "stampede-bug", "09-cache-stampede-bug" -> stampedeProtection.set(false);
            case "stampede-protected", "10-cache-stampede-protected" -> stampedeProtection.set(true);
            case "local-cache", "11-local-cache-caffeine-bug" -> localCacheEnabled.set(true);
            case "serialization", "12-serialization-release-bug" -> serializationReader.set("v2");
            case "cold-cache", "13-cold-cache-db-collapse" -> {
            }
            case "redis-outage", "14-redis-outage" -> redisMode.set(RedisMode.FAIL_OPEN);
            case "final-reference", "15-final-reference" -> scenario.set("final-reference");
            default -> scenario.set(properties.demo().defaultScenario());
        }
    }

    Dtos.DemoStateDto snapshot() {
        Map<String, Long> delays = new LinkedHashMap<>();
        delays.put("product-card", productCardDbDelayMs);
        delays.put("catalog-page", catalogPageDbDelayMs);
        delays.put("account", accountDbDelayMs);
        return new Dtos.DemoStateDto(
                scenario.get(),
                cacheEnabled.get(),
                evictOnProductUpdate.get(),
                invalidationFailure.get(),
                negativeCachingEnabled.get(),
                securityMode.get(),
                stampedeProtection.get(),
                localCacheEnabled.get(),
                redisMode.get(),
                serializationReader.get(),
                properties.instanceId(),
                KNOWN_PRODUCT_ID,
                KNOWN_ACCOUNT_ID,
                delays
        );
    }

    boolean cacheEnabled() {
        return cacheEnabled.get();
    }

    boolean evictOnProductUpdate() {
        return evictOnProductUpdate.get();
    }

    boolean invalidationFailure() {
        return invalidationFailure.get();
    }

    void invalidationFailure(boolean enabled) {
        invalidationFailure.set(enabled);
    }

    boolean negativeCachingEnabled() {
        return negativeCachingEnabled.get();
    }

    SecurityMode securityMode() {
        return securityMode.get();
    }

    RedisMode redisMode() {
        return redisMode.get();
    }

    void redisMode(RedisMode mode) {
        redisMode.set(mode);
    }

    boolean stampedeProtection() {
        return stampedeProtection.get();
    }

    boolean localCacheEnabled() {
        return localCacheEnabled.get();
    }

    String serializationReader() {
        return serializationReader.get();
    }

    Duration productCardTtl() {
        return properties.cache().productCardTtl();
    }

    Duration productBySkuTtl() {
        return properties.cache().productBySkuTtl();
    }

    Duration catalogPageTtl() {
        return properties.cache().catalogPageTtl();
    }

    Duration accountViewTtl() {
        return properties.cache().accountViewTtl();
    }

    long productCardDbDelayMs() {
        return productCardDbDelayMs;
    }

    long catalogPageDbDelayMs() {
        return catalogPageDbDelayMs;
    }

    long accountDbDelayMs() {
        return accountDbDelayMs;
    }

    void setDelay(String scenarioName, long ms) {
        switch (scenarioName) {
            case "product-card" -> productCardDbDelayMs = ms;
            case "catalog-page" -> catalogPageDbDelayMs = ms;
            case "account" -> accountDbDelayMs = ms;
            default -> throw new IllegalArgumentException("Unknown delay scenario: " + scenarioName);
        }
    }
}
