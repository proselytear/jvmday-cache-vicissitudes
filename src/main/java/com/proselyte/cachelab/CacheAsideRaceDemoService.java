package com.proselyte.cachelab;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

@Service
class CacheAsideRaceDemoService {
    private final CacheSupport cache;
    private final ProductCardCacheService productCards;
    private final ProductService products;
    private final DemoStateService state;

    CacheAsideRaceDemoService(
            CacheSupport cache,
            ProductCardCacheService productCards,
            ProductService products,
            DemoStateService state
    ) {
        this.cache = cache;
        this.productCards = productCards;
        this.products = products;
        this.state = state;
    }

    Dtos.CacheRaceResultDto run(boolean versionFenceEnabled) {
        state.applyScenario(versionFenceEnabled ? "version-fence" : "cache-aside-race");
        UUID productId = DemoStateService.KNOWN_PRODUCT_ID;
        String key = productId.toString();
        cache.clearCacheKeys(ProductCardCacheService.PRODUCT_CARD);

        CountDownLatch loadedFromDb = new CountDownLatch(1);
        CountDownLatch allowCachePut = new CountDownLatch(1);
        CompletableFuture<ReaderOutcome> reader = CompletableFuture.supplyAsync(() -> {
            Dtos.ProductCardCacheDto loaded = productCards.loadDirect(productId);
            loadedFromDb.countDown();
            await(allowCachePut, "cache put release");
            boolean accepted;
            if (versionFenceEnabled) {
                accepted = cache.setVersionFenced(
                        ProductCardCacheService.PRODUCT_CARD,
                        key,
                        loaded,
                        loaded.version(),
                        state.productCardTtl()
                );
            } else {
                cache.set(
                        ProductCardCacheService.PRODUCT_CARD,
                        key,
                        loaded,
                        state.productCardTtl()
                );
                accepted = true;
            }
            return new ReaderOutcome(loaded, accepted);
        });

        try {
            await(loadedFromDb, "reader DB load");
            Dtos.ProductDto committed = products.updateProduct(
                    productId,
                    new Dtos.UpdateProductRequest(
                            "Race demo " + System.nanoTime(),
                            null,
                            null,
                            null
                    )
            );
            allowCachePut.countDown();
            ReaderOutcome outcome = reader.orTimeout(10, TimeUnit.SECONDS).join();
            Dtos.ProductCardCacheDto cached = cache.get(
                    ProductCardCacheService.PRODUCT_CARD,
                    key,
                    Dtos.ProductCardCacheDto.class
            );
            Long cachedVersion = cached == null ? null : cached.version();
            boolean stale = cachedVersion != null && cachedVersion < committed.version();
            return new Dtos.CacheRaceResultDto(
                    versionFenceEnabled,
                    outcome.loaded().version(),
                    committed.version(),
                    cachedVersion,
                    stale,
                    !outcome.accepted()
            );
        } finally {
            allowCachePut.countDown();
        }
    }

    private void await(CountDownLatch latch, String phase) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for " + phase);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for " + phase, ex);
        }
    }

    private record ReaderOutcome(Dtos.ProductCardCacheDto loaded, boolean accepted) {
    }
}
