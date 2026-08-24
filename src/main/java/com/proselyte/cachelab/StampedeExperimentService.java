package com.proselyte.cachelab;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
class StampedeExperimentService {
    private final ProductRepository products;
    private final DatabaseDelayService delays;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final CatalogService catalog;

    StampedeExperimentService(
            ProductRepository products,
            DatabaseDelayService delays,
            DemoStateService state,
            DemoMetrics metrics,
            CatalogService catalog
    ) {
        this.products = products;
        this.delays = delays;
        this.state = state;
        this.metrics = metrics;
        this.catalog = catalog;
    }

    @Cacheable(cacheNames = "catalog-sync-false", key = "#page", sync = false)
    public Dtos.CatalogPageDto nonLockingSyncFalse(int page) {
        return load(page, "non-locking-sync-false");
    }

    @Cacheable(cacheNames = "catalog-sync-true", key = "#page", sync = true)
    public Dtos.CatalogPageDto nonLockingSyncTrue(int page) {
        return load(page, "non-locking-sync-true");
    }

    @Cacheable(
            cacheNames = "catalog-locking-sync",
            key = "#page",
            sync = true,
            cacheManager = "lockingCacheManager"
    )
    public Dtos.CatalogPageDto lockingSyncTrue(int page) {
        return load(page, "locking-sync-true");
    }

    public Dtos.CatalogPageDto customPerKeyGuard(int page) {
        return catalog.getCatalogPageForExperiment(page);
    }

    private Dtos.CatalogPageDto load(int page, String scenario) {
        Instant started = Instant.now();
        metrics.loaderInvocation("catalog-page", scenario);
        delays.delayInJdbcPath(state.catalogPageDbDelayMs());
        List<Dtos.CatalogItemDto> items = products.findByStatusOrderBySkuAsc(
                        ProductStatus.ACTIVE,
                        PageRequest.of(Math.max(0, page - 1), 20)
                )
                .stream()
                .map(product -> new Dtos.CatalogItemDto(
                        product.id,
                        product.sku,
                        product.name,
                        product.price,
                        product.version
                ))
                .toList();
        Dtos.CatalogPageDto dto = new Dtos.CatalogPageDto(page, 20, items, Instant.now());
        metrics.catalogLoader(Duration.between(started, Instant.now()), scenario);
        return dto;
    }
}
