package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class DemoStateServiceTests {

    @Test
    void staleScenarioDisablesEvictionButKeepsCacheEnabled() {
        DemoStateService state = new DemoStateService(properties("final-reference"));

        state.applyScenario("03-stale-data-bug");

        assertThat(state.snapshot().scenario()).isEqualTo("03-stale-data-bug");
        assertThat(state.cacheEnabled()).isTrue();
        assertThat(state.evictOnProductUpdate()).isFalse();
        assertThat(state.securityMode()).isEqualTo(SecurityMode.SAFE_AUTH_BEFORE_CACHE);
    }

    @Test
    void redisOutageScenarioStartsInFailOpenMode() {
        DemoStateService state = new DemoStateService(properties("final-reference"));

        state.applyScenario("14-redis-outage");

        assertThat(state.redisMode()).isEqualTo(RedisMode.FAIL_OPEN);
        assertThat(state.snapshot().scenario()).isEqualTo("14-redis-outage");
    }

    @Test
    void controlledFallbackAppearsOnlyAfterNaiveCacheScenarios() {
        DemoStateService state = new DemoStateService(properties("final-reference"));

        assertThat(state.controlledDbFallback()).isTrue();

        state.applyScenario("01-cacheable-happy-path");
        assertThat(state.controlledDbFallback()).isFalse();

        state.applyScenario("13-cold-cache-db-collapse");
        assertThat(state.controlledDbFallback()).isFalse();

        state.applyScenario("15-final-reference");
        assertThat(state.controlledDbFallback()).isTrue();
    }

    @Test
    void coldCacheRebuildMetricIsEnabledOnlyForItsOwnScenario() {
        DemoStateService state = new DemoStateService(properties("final-reference"));

        state.applyScenario("00-baseline-no-cache");
        assertThat(state.coldCacheScenario()).isFalse();

        state.applyScenario("13-cold-cache-db-collapse");
        assertThat(state.coldCacheScenario()).isTrue();

        state.applyScenario("15-final-reference");
        assertThat(state.coldCacheScenario()).isFalse();
    }

    @Test
    void phaseGaugeSeparatesBeforeAndAfterForGrafana() {
        CacheLabProperties properties = properties("final-reference");
        DemoStateService state = new DemoStateService(properties);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        new DemoPhaseMetrics(registry, state, properties);

        assertThat(registry.get("cache_demo_phase").gauge().value()).isEqualTo(1);

        state.applyScenario("00-baseline-no-cache");
        assertThat(registry.get("cache_demo_phase").gauge().value()).isZero();

        state.applyScenario("01-cacheable-happy-path");
        assertThat(registry.get("cache_demo_phase").gauge().value()).isEqualTo(1);
    }

    @Test
    void unknownScenarioIsRejectedWithoutChangingCurrentState() {
        DemoStateService state = new DemoStateService(properties("15-final-reference"));

        assertThatThrownBy(() -> state.applyScenario("unknown"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown demo scenario: unknown");

        assertThat(state.snapshot().scenario()).isEqualTo("final-reference");
    }

    @Test
    void localCacheScenarioUsesTheIntentionallyUnsafeNonFencedPath() {
        DemoStateService state = new DemoStateService(properties("final-reference"));

        state.applyScenario("11-local-cache-caffeine-bug");

        assertThat(state.localCacheEnabled()).isTrue();
        assertThat(state.versionFenceEnabled()).isFalse();
    }

    @Test
    void hiddenDbDegradationKeepsCacheButRemovesFallbackProtection() {
        DemoStateService state = new DemoStateService(properties("final-reference"));

        state.applyScenario("hidden-db-degradation");

        assertThat(state.cacheEnabled()).isTrue();
        assertThat(state.controlledDbFallback()).isFalse();
        assertThat(state.snapshot().scenario()).isEqualTo("hidden-db-degradation");
    }

    @Test
    void serializationMigrationAllowsEveryRequestToRepairAnOldPayload() {
        DemoStateService state = new DemoStateService(properties("final-reference"));

        state.applyScenario("12-serialization-release-bug");

        assertThat(state.controlledDbFallback()).isFalse();
        assertThat(state.serializationReader()).isEqualTo("v2");
    }

    private CacheLabProperties properties(String defaultScenario) {
        return new CacheLabProperties(
                "test-instance",
                new CacheLabProperties.Demo(defaultScenario, 80, 300, 50, false),
                new CacheLabProperties.Cache("v3", Duration.ofSeconds(30), Duration.ofSeconds(30), Duration.ofSeconds(15), Duration.ofSeconds(60), 15),
                new CacheLabProperties.Fallback(4, 20)
        );
    }
}
