package com.proselyte.cachelab;

import io.micrometer.core.instrument.Timer;
import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
class ProductCardCacheService {
    static final String PRODUCT_CARD = "product-card";

    private final ProductRepository products;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final DatabaseDelayService delays;
    private final CacheFailureContext failureContext;
    private final DbFallbackGuard dbFallbackGuard;

    ProductCardCacheService(
            ProductRepository products,
            DemoStateService state,
            DemoMetrics metrics,
            DatabaseDelayService delays,
            CacheFailureContext failureContext,
            DbFallbackGuard dbFallbackGuard
    ) {
        this.products = products;
        this.state = state;
        this.metrics = metrics;
        this.delays = delays;
        this.failureContext = failureContext;
        this.dbFallbackGuard = dbFallbackGuard;
    }

    @Cacheable(
            cacheNames = PRODUCT_CARD,
            key = "#productId",
            cacheResolver = "redisCircuitCacheResolver"
    )
    public Dtos.ProductCardCacheDto getProductCard(UUID productId) {
        boolean cacheGetFailed = failureContext.consumeGetFailure(PRODUCT_CARD);
        if (cacheGetFailed) {
            return dbFallbackGuard.execute(PRODUCT_CARD, () -> loadDirect(productId));
        }
        return loadForCacheMiss(productId);
    }

    Dtos.ProductCardCacheDto loadForCacheMiss(UUID productId) {
        if (state.controlledDbFallback()) {
            return dbFallbackGuard.execute(PRODUCT_CARD, () -> loadDirect(productId));
        }
        return loadDirect(productId);
    }

    Dtos.ProductCardCacheDto loadDirect(UUID productId) {
        Timer.Sample sample = metrics.start();
        if (state.coldCacheScenario()) {
            metrics.coldCacheRebuild(PRODUCT_CARD);
        }
        metrics.loaderInvocation(PRODUCT_CARD, "product-card");
        delays.delayInJdbcPath(state.productCardDbDelayMs());
        Product product = products.findById(productId).orElseThrow(ProductNotFoundException::new);
        metrics.productCardDbLoad(sample);
        return new Dtos.ProductCardCacheDto(
                product.id,
                product.sku,
                product.name,
                product.description,
                product.price,
                product.status,
                product.version,
                product.updatedAt,
                2
        );
    }

    @CacheEvict(
            cacheNames = PRODUCT_CARD,
            key = "#productId",
            cacheManager = "immediateCacheManager"
    )
    public void evictAfterCommit(UUID productId) {
        // Перехватчик кэша удаляет значение после возврата из метода.
    }

    @CacheEvict(
            cacheNames = PRODUCT_CARD,
            allEntries = true,
            cacheManager = "immediateCacheManager"
    )
    public void clearAll() {
        // Перехватчик кэша очищает область после возврата из метода.
    }
}
