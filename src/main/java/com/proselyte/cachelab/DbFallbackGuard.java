package com.proselyte.cachelab;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
class DbFallbackGuard {
    private final int maxConcurrentLoads;
    private final int maxLoadsPerSecond;
    private final DemoMetrics metrics;
    private final LongSupplier epochSecond;
    private final ConcurrentHashMap<String, Budget> budgets = new ConcurrentHashMap<>();

    @Autowired
    DbFallbackGuard(CacheLabProperties properties, DemoMetrics metrics) {
        this(properties, metrics, () -> System.currentTimeMillis() / 1000);
    }

    DbFallbackGuard(CacheLabProperties properties, DemoMetrics metrics, LongSupplier epochSecond) {
        this.maxConcurrentLoads = Math.max(1, properties.fallback().maxConcurrentLoads());
        this.maxLoadsPerSecond = Math.max(1, properties.fallback().maxLoadsPerSecond());
        this.metrics = metrics;
        this.epochSecond = epochSecond;
    }

    <T> T execute(String cacheName, Supplier<T> loader) {
        Budget budget = budgets.computeIfAbsent(cacheName, ignored -> new Budget(maxConcurrentLoads));
        if (!budget.concurrentLoads.tryAcquire()) {
            metrics.dbFallbackDecision(cacheName, "bulkhead-rejected");
            metrics.cacheLoadFailure(cacheName, "bulkhead-rejected");
            throw new CacheLoadRejectedException("DB fallback concurrency budget exhausted for " + cacheName);
        }
        try {
            if (!acquireRateBudget(budget)) {
                metrics.dbFallbackDecision(cacheName, "rate-rejected");
                metrics.cacheLoadFailure(cacheName, "rate-rejected");
                throw new CacheLoadRejectedException("DB fallback rate budget exhausted for " + cacheName);
            }
            metrics.dbFallbackDecision(cacheName, "permitted");
            try {
                return loader.get();
            } catch (RuntimeException exception) {
                metrics.cacheLoadFailure(cacheName, "loader-error");
                throw exception;
            }
        } finally {
            budget.concurrentLoads.release();
        }
    }

    private boolean acquireRateBudget(Budget budget) {
        long second = epochSecond.getAsLong();
        synchronized (budget) {
            if (budget.windowSecond != second) {
                budget.windowSecond = second;
                budget.loadsInWindow = 0;
            }
            budget.loadsInWindow++;
            return budget.loadsInWindow <= maxLoadsPerSecond;
        }
    }

    private static final class Budget {
        private final Semaphore concurrentLoads;
        private long windowSecond = Long.MIN_VALUE;
        private int loadsInWindow;

        private Budget(int maxConcurrentLoads) {
            this.concurrentLoads = new Semaphore(maxConcurrentLoads, true);
        }
    }
}

class CacheLoadRejectedException extends RuntimeException {
    CacheLoadRejectedException(String message) {
        super(message);
    }
}
