package com.proselyte.cachelab;

import static net.logstash.logback.argument.StructuredArguments.kv;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
class CatalogService {
    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);
    private static final String CATALOG_PAGE = "catalog-page";
    private static final Duration MAX_STALE = Duration.ofSeconds(60);

    private final ProductRepository products;
    private final CacheSupport cache;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final DatabaseDelayService delays;
    private final DistributedSingleFlight singleFlight;
    private final DbFallbackGuard dbFallbackGuard;
    private final CacheConfiguration cacheConfiguration;
    private final CacheLabProperties properties;
    private final ConcurrentHashMap<Integer, Dtos.CatalogPageDto> lastKnownGood = new ConcurrentHashMap<>();

    CatalogService(
            ProductRepository products,
            CacheSupport cache,
            DemoStateService state,
            DemoMetrics metrics,
            DatabaseDelayService delays,
            DistributedSingleFlight singleFlight,
            DbFallbackGuard dbFallbackGuard,
            CacheConfiguration cacheConfiguration,
            CacheLabProperties properties
    ) {
        this.products = products;
        this.cache = cache;
        this.state = state;
        this.metrics = metrics;
        this.delays = delays;
        this.singleFlight = singleFlight;
        this.dbFallbackGuard = dbFallbackGuard;
        this.cacheConfiguration = cacheConfiguration;
        this.properties = properties;
    }

    Dtos.CatalogPageDto getCatalogPage(int page) {
        return getCatalogPage(page, "catalog-page");
    }

    Dtos.CatalogPageDto getCatalogPageForExperiment(int page) {
        return getCatalogPage(page, "per-key-guard");
    }

    private Dtos.CatalogPageDto getCatalogPage(int page, String metricScenario) {
        String key = "page:" + page;
        Dtos.CatalogPageDto cached = cache.get(CATALOG_PAGE, key, Dtos.CatalogPageDto.class);
        if (cached != null) {
            return cached;
        }
        if (!state.stampedeProtection()) {
            return loadAndCache(page, key, metricScenario);
        }
        try {
            return singleFlight.execute(CATALOG_PAGE, key, () ->
                    cache.get(CATALOG_PAGE, key, Dtos.CatalogPageDto.class), () -> {
                if (!state.controlledDbFallback()) {
                    return loadAndCache(page, key, metricScenario);
                }
                return dbFallbackGuard.execute(
                        CATALOG_PAGE,
                        () -> loadAndCache(page, key, metricScenario)
                );
            });
        } catch (CacheLoadRejectedException ex) {
            Dtos.CatalogPageDto stale = lastKnownGood.get(page);
            if (stale != null
                    && Duration.between(stale.generatedAt(), Instant.now()).compareTo(MAX_STALE) <= 0) {
                metrics.dbFallbackDecision(CATALOG_PAGE, "stale-served");
                return stale;
            }
            metrics.dbFallbackDecision(CATALOG_PAGE, stale == null ? "stale-missing" : "stale-expired");
            throw ex;
        }
    }

    private Dtos.CatalogPageDto loadAndCache(int page, String key, String metricScenario) {
        Instant started = Instant.now();
        metrics.loaderInvocation(CATALOG_PAGE, metricScenario);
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
        lastKnownGood.put(page, dto);
        cache.set(CATALOG_PAGE, key, dto, cacheConfiguration.jittered(state.catalogPageTtl(), properties));
        metrics.catalogLoader(Duration.between(started, Instant.now()), metricScenario);
        return dto;
    }
}
