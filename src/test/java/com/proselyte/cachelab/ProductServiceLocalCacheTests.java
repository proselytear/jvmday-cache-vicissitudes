package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductServiceLocalCacheTests {
    private static final UUID PRODUCT_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void localCacheHitDoesNotQueryPostgresToCheckFreshness() {
        ProductRepository products = mock(ProductRepository.class);
        CacheSupport cache = mock(CacheSupport.class);
        DemoStateService state = localCacheState();
        Dtos.ProductCardCacheDto cached = productCard(3);
        when(cache.get("product-card", PRODUCT_ID.toString(), Dtos.ProductCardCacheDto.class))
                .thenReturn(cached);
        ProductService service = service(products, cache, state, mock(DemoMetrics.class));

        assertThat(service.getProductCard(PRODUCT_ID).version()).isEqualTo(3);
        assertThat(service.getProductCard(PRODUCT_ID).version()).isEqualTo(3);

        verify(cache, times(1)).get("product-card", PRODUCT_ID.toString(), Dtos.ProductCardCacheDto.class);
        verify(products, never()).findById(PRODUCT_ID);
    }

    @Test
    void explicitProbeDetectsAStaleLocalEntry() {
        ProductRepository products = mock(ProductRepository.class);
        CacheSupport cache = mock(CacheSupport.class);
        DemoMetrics metrics = mock(DemoMetrics.class);
        DemoStateService state = localCacheState();
        when(cache.get("product-card", PRODUCT_ID.toString(), Dtos.ProductCardCacheDto.class))
                .thenReturn(productCard(3));
        Product current = new Product(PRODUCT_ID, "sku-0001", "Product", "Description", BigDecimal.TEN);
        current.version = 4;
        when(products.findById(PRODUCT_ID)).thenReturn(Optional.of(current));
        ProductService service = service(products, cache, state, metrics);
        service.getProductCard(PRODUCT_ID);

        Dtos.StaleCheckDto result = service.checkLocalStale(PRODUCT_ID);

        assertThat(result.stale()).isTrue();
        assertThat(result.cacheVersion()).isEqualTo(3);
        assertThat(result.dbVersion()).isEqualTo(4);
        verify(metrics).localCacheStaleRead();
    }

    private DemoStateService localCacheState() {
        DemoStateService state = mock(DemoStateService.class);
        when(state.cacheEnabled()).thenReturn(true);
        when(state.localCacheEnabled()).thenReturn(true);
        when(state.productCardTtl()).thenReturn(Duration.ofSeconds(30));
        return state;
    }

    private ProductService service(
            ProductRepository products,
            CacheSupport cache,
            DemoStateService state,
            DemoMetrics metrics
    ) {
        return new ProductService(
                products,
                mock(ProductPriceRepository.class),
                mock(ProductInventoryRepository.class),
                cache,
                mock(ProductCardCacheService.class),
                mock(CacheInvalidationOutboxService.class),
                state,
                metrics,
                mock(DbFallbackGuard.class),
                new ObjectMapper()
        );
    }

    private Dtos.ProductCardCacheDto productCard(long version) {
        return new Dtos.ProductCardCacheDto(
                PRODUCT_ID,
                "sku-0001",
                "Product 1",
                "Demo product",
                BigDecimal.TEN,
                ProductStatus.ACTIVE,
                version,
                Instant.parse("2026-08-23T10:00:00Z"),
                2
        );
    }
}
