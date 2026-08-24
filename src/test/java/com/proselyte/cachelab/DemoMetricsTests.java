package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class DemoMetricsTests {

    @Test
    void oneShotDashboardCountersExistAtZeroBeforeTheFirstEvent() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        new DemoMetrics(registry, properties());

        assertZero(registry, "cache_demo_deserialization_errors");
        assertZero(registry, "cache_demo_db_fallback");
        assertZero(registry, "cache_demo_local_cache_stale_reads");
        assertZero(registry, "cache_demo_stale_put_rejected");
        assertZero(registry, "cache_demo_cache_eviction_errors");
        assertThat(registry.find("cache_demo_cache_load_failures").counters())
                .hasSize(6)
                .allMatch(counter -> counter.count() == 0.0);
        assertThat(registry.find("cache_demo_db_fallback_decisions").counters())
                .hasSize(9)
                .allMatch(counter -> counter.count() == 0.0);
        assertThat(registry.find("cache_demo_invalidation_outbox").counters())
                .hasSize(3)
                .allMatch(counter -> counter.count() == 0.0);
    }

    private void assertZero(SimpleMeterRegistry registry, String name) {
        Counter counter = registry.find(name).counter();
        assertThat(counter).as(name).isNotNull();
        assertThat(counter.count()).as(name).isZero();
    }

    private CacheLabProperties properties() {
        return new CacheLabProperties(
                "test-instance",
                new CacheLabProperties.Demo("final-reference", 80, 300, 50, false),
                new CacheLabProperties.Cache(
                        "v3",
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(15),
                        Duration.ofSeconds(60),
                        15
                ),
                new CacheLabProperties.Fallback(4, 20)
        );
    }
}
