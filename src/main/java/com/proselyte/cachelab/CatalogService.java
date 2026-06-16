package com.proselyte.cachelab;

import static net.logstash.logback.argument.StructuredArguments.kv;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
class CatalogService {
    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);
    private static final String CATALOG_PAGE = "catalog-page";

    private final ProductRepository products;
    private final CacheSupport cache;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final DatabaseDelayService delays;
    private final SingleFlight singleFlight;
    private final CacheConfiguration cacheConfiguration;
    private final CacheLabProperties properties;

    CatalogService(
            ProductRepository products,
            CacheSupport cache,
            DemoStateService state,
            DemoMetrics metrics,
            DatabaseDelayService delays,
            SingleFlight singleFlight,
            CacheConfiguration cacheConfiguration,
            CacheLabProperties properties
    ) {
        this.products = products;
        this.cache = cache;
        this.state = state;
        this.metrics = metrics;
        this.delays = delays;
        this.singleFlight = singleFlight;
        this.cacheConfiguration = cacheConfiguration;
        this.properties = properties;
    }

    Dtos.CatalogPageDto getCatalogPage(int page) {
        String key = "page:" + page;
        Dtos.CatalogPageDto cached = cache.get(CATALOG_PAGE, key, Dtos.CatalogPageDto.class);
        if (cached != null) {
            return cached;
        }
        if (!state.stampedeProtection()) {
            return loadAndCache(page, key);
        }
        return singleFlight.execute(key, () -> {
            Dtos.CatalogPageDto secondCheck = cache.get(CATALOG_PAGE, key, Dtos.CatalogPageDto.class);
            if (secondCheck != null) {
                return secondCheck;
            }
            return loadAndCache(page, key);
        });
    }

    private Dtos.CatalogPageDto loadAndCache(int page, String key) {
        Instant started = Instant.now();
        metrics.loaderInvocation(CATALOG_PAGE, "catalog-page");
        log.info("cache_stampede_loader_invoked {} {}",
                kv("event", "cache_stampede_loader_invoked"),
                kv("cacheName", CATALOG_PAGE),
                kv("key", key));
        delays.delayInJdbcPath(state.catalogPageDbDelayMs());
        List<Dtos.CatalogItemDto> items = products.findByStatusOrderBySkuAsc(ProductStatus.ACTIVE, PageRequest.of(Math.max(0, page - 1), 20))
                .stream()
                .map(product -> new Dtos.CatalogItemDto(product.id, product.sku, product.name, product.price, product.version))
                .toList();
        Dtos.CatalogPageDto dto = new Dtos.CatalogPageDto(page, 20, items, Instant.now());
        cache.set(CATALOG_PAGE, key, dto, cacheConfiguration.jittered(state.catalogPageTtl(), properties));
        metrics.catalogLoader(Duration.between(started, Instant.now()));
        return dto;
    }
}
