package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductServiceVersionFenceTests {
    private static final UUID PRODUCT_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void finalReferenceWritesCacheMissThroughVersionFence() {
        CacheSupport cache = mock(CacheSupport.class);
        ProductCardCacheService productCards = mock(ProductCardCacheService.class);
        DemoStateService state = mock(DemoStateService.class);
        Dtos.ProductCardCacheDto loaded = productCard(12);
        when(state.cacheEnabled()).thenReturn(true);
        when(state.localCacheEnabled()).thenReturn(false);
        when(state.versionFenceEnabled()).thenReturn(true);
        when(state.productCardTtl()).thenReturn(Duration.ofSeconds(30));
        when(cache.get("product-card", PRODUCT_ID.toString(), Dtos.ProductCardCacheDto.class))
                .thenReturn(null);
        when(productCards.loadForCacheMiss(PRODUCT_ID)).thenReturn(loaded);
        ProductService service = service(cache, productCards, state);

        Dtos.ProductCardDto result = service.getProductCard(PRODUCT_ID);

        assertThat(result.version()).isEqualTo(12);
        verify(cache).setVersionFenced(
                eq("product-card"),
                eq(PRODUCT_ID.toString()),
                eq(loaded),
                eq(12L),
                eq(Duration.ofSeconds(30))
        );
        verify(productCards, never()).getProductCard(PRODUCT_ID);
    }

    @Test
    void finalReferenceReturnsFencedCacheHitWithoutDbLoad() {
        CacheSupport cache = mock(CacheSupport.class);
        ProductCardCacheService productCards = mock(ProductCardCacheService.class);
        DemoStateService state = mock(DemoStateService.class);
        Dtos.ProductCardCacheDto cached = productCard(15);
        when(state.cacheEnabled()).thenReturn(true);
        when(state.localCacheEnabled()).thenReturn(false);
        when(state.versionFenceEnabled()).thenReturn(true);
        when(cache.get("product-card", PRODUCT_ID.toString(), Dtos.ProductCardCacheDto.class))
                .thenReturn(cached);
        ProductService service = service(cache, productCards, state);

        Dtos.ProductCardDto result = service.getProductCard(PRODUCT_ID);

        assertThat(result.version()).isEqualTo(15);
        verify(productCards, never()).loadForCacheMiss(PRODUCT_ID);
    }

    private static ProductService service(
            CacheSupport cache,
            ProductCardCacheService productCards,
            DemoStateService state
    ) {
        return new ProductService(
                mock(ProductRepository.class),
                mock(ProductPriceRepository.class),
                mock(ProductInventoryRepository.class),
                cache,
                productCards,
                mock(CacheInvalidationOutboxService.class),
                state,
                mock(DemoMetrics.class),
                mock(DbFallbackGuard.class),
                new ObjectMapper()
        );
    }

    private static Dtos.ProductCardCacheDto productCard(long version) {
        return new Dtos.ProductCardCacheDto(
                PRODUCT_ID,
                "sku-0001",
                "Product 1",
                "Demo product",
                new BigDecimal("10.10"),
                ProductStatus.ACTIVE,
                version,
                Instant.parse("2026-07-27T10:00:00Z"),
                2
        );
    }
}
