package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class DistributedSingleFlightTests {
    private StringRedisTemplate redis;
    private ValueOperations<String, String> values;
    private DistributedSingleFlight singleFlight;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        DemoStateService state = mock(DemoStateService.class);
        RedisFailureCircuit circuit = mock(RedisFailureCircuit.class);
        when(state.redisMode()).thenReturn(RedisMode.NORMAL);
        when(circuit.isOpen()).thenReturn(false);
        singleFlight = new DistributedSingleFlight(
                redis,
                properties(),
                state,
                circuit,
                new SingleFlight()
        );
    }

    @Test
    void lockOwnerLoadsValue() throws Exception {
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        AtomicInteger loads = new AtomicInteger();

        String result = singleFlight.execute(
                "catalog-page",
                "page:1",
                () -> null,
                () -> {
                    loads.incrementAndGet();
                    return "loaded";
                }
        );

        assertThat(result).isEqualTo("loaded");
        assertThat(loads).hasValue(1);
    }

    @Test
    void waiterReturnsValuePublishedByOwnerWithoutLoading() throws Exception {
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);
        @SuppressWarnings("unchecked")
        Callable<String> loader = mock(Callable.class);

        String result = singleFlight.execute(
                "catalog-page",
                "page:1",
                () -> "cached",
                loader
        );

        assertThat(result).isEqualTo("cached");
        verify(loader, never()).call();
    }

    @Test
    void redisFailureFallsBackToLocalSingleFlight() {
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenThrow(new RedisConnectionFailureException("Redis unavailable"));
        AtomicInteger loads = new AtomicInteger();

        String result = singleFlight.execute(
                "catalog-page",
                "page:1",
                () -> null,
                () -> {
                    loads.incrementAndGet();
                    return "local";
                }
        );

        assertThat(result).isEqualTo("local");
        assertThat(loads).hasValue(1);
    }

    @Test
    void localWaiterReceivesTheOriginalRuntimeFailure() throws Exception {
        SingleFlight local = new SingleFlight();
        CountDownLatch ownerStarted = new CountDownLatch(1);
        CountDownLatch releaseOwner = new CountDownLatch(1);
        CountDownLatch waiterStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<String> owner = executor.submit(() -> local.execute("catalog:1", () -> {
                ownerStarted.countDown();
                releaseOwner.await(2, TimeUnit.SECONDS);
                throw new CacheLoadRejectedException("fallback rejected");
            }));
            assertThat(ownerStarted.await(2, TimeUnit.SECONDS)).isTrue();
            Future<String> waiter = executor.submit(() -> {
                waiterStarted.countDown();
                return local.execute("catalog:1", () -> "unexpected second load");
            });
            assertThat(waiterStarted.await(2, TimeUnit.SECONDS)).isTrue();
            Thread.sleep(50);
            releaseOwner.countDown();

            assertThatThrownBy(() -> owner.get(2, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(CacheLoadRejectedException.class);
            assertThatThrownBy(() -> waiter.get(2, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(CacheLoadRejectedException.class);
        } finally {
            releaseOwner.countDown();
            executor.shutdownNow();
        }
    }

    private CacheLabProperties properties() {
        return new CacheLabProperties(
                "single-flight-test",
                new CacheLabProperties.Demo("final-reference", 0, 0, 0, false),
                new CacheLabProperties.Cache(
                        "v3",
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(15),
                        Duration.ofSeconds(60),
                        0
                ),
                new CacheLabProperties.Fallback(4, 20)
        );
    }
}
