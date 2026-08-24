package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DbFallbackGuardTests {
    private SimpleMeterRegistry registry;
    private DemoMetrics metrics;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        metrics = new DemoMetrics(registry, properties());
    }

    @Test
    void concurrencyBudgetsAreIndependentPerCacheRegion() throws Exception {
        DbFallbackGuard guard = new DbFallbackGuard(
                properties(),
                metrics
        );
        CountDownLatch productLoadStarted = new CountDownLatch(1);
        CountDownLatch releaseProductLoad = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            Future<String> productLoad = executor.submit(() -> guard.execute("product-card", () -> {
                productLoadStarted.countDown();
                await(releaseProductLoad);
                return "product";
            }));
            assertThat(productLoadStarted.await(2, TimeUnit.SECONDS)).isTrue();

            assertThat(guard.execute("catalog-page", () -> "catalog")).isEqualTo("catalog");
            assertThatThrownBy(() -> guard.execute("product-card", () -> "second-product"))
                    .isInstanceOf(CacheLoadRejectedException.class)
                    .hasMessageContaining("product-card");
            assertThat(loadFailures("bulkhead-rejected")).isEqualTo(1.0);

            releaseProductLoad.countDown();
            assertThat(productLoad.get(2, TimeUnit.SECONDS)).isEqualTo("product");
        } finally {
            releaseProductLoad.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void rateBudgetResetsExactlyAtTheNextSecond() {
        AtomicLong second = new AtomicLong(100);
        CacheLabProperties properties = properties(1, 2);
        DbFallbackGuard guard = new DbFallbackGuard(
                properties,
                new DemoMetrics(registry, properties),
                second::get
        );

        assertThat(guard.execute("product-card", () -> "first")).isEqualTo("first");
        assertThat(guard.execute("product-card", () -> "second")).isEqualTo("second");
        assertThatThrownBy(() -> guard.execute("product-card", () -> "rejected"))
                .isInstanceOf(CacheLoadRejectedException.class)
                .hasMessageContaining("rate budget");
        assertThat(loadFailures("rate-rejected")).isEqualTo(1.0);

        second.incrementAndGet();

        assertThat(guard.execute("product-card", () -> "next-window")).isEqualTo("next-window");
    }

    @Test
    void loaderExceptionsAreReportedSeparately() {
        DbFallbackGuard guard = new DbFallbackGuard(properties(), metrics);

        assertThatThrownBy(() -> guard.execute("product-card", () -> {
            throw new IllegalStateException("database unavailable");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(loadFailures("loader-error")).isEqualTo(1.0);
    }

    private double loadFailures(String outcome) {
        return registry.find("cache_demo_cache_load_failures")
                .tag("cache_name", "product-card")
                .tag("outcome", outcome)
                .counter()
                .count();
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(2, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for test latch");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    private static CacheLabProperties properties() {
        return properties(1, 100);
    }

    private static CacheLabProperties properties(int maxConcurrentLoads, int maxLoadsPerSecond) {
        return new CacheLabProperties(
                "fallback-test",
                new CacheLabProperties.Demo("final-reference", 0, 0, 0, false),
                new CacheLabProperties.Cache(
                        "v3",
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(15),
                        Duration.ofSeconds(60),
                        0
                ),
                new CacheLabProperties.Fallback(maxConcurrentLoads, maxLoadsPerSecond)
        );
    }
}
