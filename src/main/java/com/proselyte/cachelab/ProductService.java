package com.proselyte.cachelab;

import static net.logstash.logback.argument.StructuredArguments.kv;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.Timer;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class ProductService {
    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final String PRODUCT_CARD = "product-card";
    private static final String PRODUCT_BY_SKU = "product-by-sku";
    private static final String NOT_FOUND = "NOT_FOUND";

    private final ProductRepository products;
    private final ProductPriceRepository prices;
    private final ProductInventoryRepository inventory;
    private final CacheSupport cache;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final DatabaseDelayService delays;
    private final CacheConfiguration cacheConfiguration;
    private final CacheLabProperties properties;
    private final Cache<String, Dtos.ProductCardCacheDto> localProductCards = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .recordStats()
            .build();

    ProductService(
            ProductRepository products,
            ProductPriceRepository prices,
            ProductInventoryRepository inventory,
            CacheSupport cache,
            DemoStateService state,
            DemoMetrics metrics,
            DatabaseDelayService delays,
            CacheConfiguration cacheConfiguration,
            CacheLabProperties properties
    ) {
        this.products = products;
        this.prices = prices;
        this.inventory = inventory;
        this.cache = cache;
        this.state = state;
        this.metrics = metrics;
        this.delays = delays;
        this.cacheConfiguration = cacheConfiguration;
        this.properties = properties;
    }

    Dtos.ProductCardDto getProductCard(UUID productId) {
        String key = productId.toString();
        if (state.localCacheEnabled()) {
            Dtos.ProductCardCacheDto local = localProductCards.getIfPresent(key);
            if (local != null) {
                detectStale(productId, local.version(), true, "/api/products/{productId}/card");
                return local.toApi();
            }
        }
        if (state.cacheEnabled()) {
            try {
                Dtos.ProductCardCacheDto cached = cache.get(PRODUCT_CARD, key, Dtos.ProductCardCacheDto.class);
                if (cached != null) {
                    if (cached.schemaVersion() < 2) {
                        throw new CacheDeserializationException(new IllegalStateException("Unsupported product-card cache schema v" + cached.schemaVersion()));
                    }
                    detectStale(productId, cached.version(), false, "/api/products/{productId}/card");
                    if (state.localCacheEnabled()) {
                        localProductCards.put(key, cached);
                    }
                    return cached.toApi();
                }
            } catch (CacheDeserializationException ex) {
                metrics.deserializationError();
                metrics.dbFallback(PRODUCT_CARD, "serialization");
                log.warn("cache_deserialization_failed {} {}",
                        kv("event", "cache_deserialization_failed"),
                        kv("cacheName", PRODUCT_CARD),
                        ex);
            }
        }
        metrics.coldCacheRebuild(PRODUCT_CARD);
        Dtos.ProductCardCacheDto loaded = loadProductCard(productId);
        if (state.cacheEnabled()) {
            cache.set(PRODUCT_CARD, key, loaded, cacheConfiguration.jittered(state.productCardTtl(), properties));
        }
        if (state.localCacheEnabled()) {
            localProductCards.put(key, loaded);
        }
        return loaded.toApi();
    }

    @Transactional
    Dtos.ProductDto createProduct(Dtos.CreateProductRequest request) {
        Product product = new Product(
                UUID.randomUUID(),
                request.sku(),
                request.name() == null ? request.sku() : request.name(),
                request.description() == null ? "Created during demo" : request.description(),
                request.price() == null ? BigDecimal.TEN : request.price()
        );
        Product saved = products.save(product);
        prices.save(new ProductPrice(saved.id, saved.price));
        inventory.save(new ProductInventory(saved.id));
        return toDto(saved);
    }

    @Transactional
    Dtos.ProductDto updateProduct(UUID productId, Dtos.UpdateProductRequest request) {
        Product product = products.findById(productId).orElseThrow(ProductNotFoundException::new);
        product.update(request);
        Product saved = products.save(product);
        if (state.evictOnProductUpdate()) {
            try {
                cache.evict(PRODUCT_CARD, productId.toString());
                metrics.invalidationLag(Duration.between(saved.updatedAt, Instant.now()).abs());
            } catch (CacheEvictionFailedException ex) {
                log.warn("cache_eviction_failed {} {} {}",
                        kv("event", "cache_eviction_failed"),
                        kv("productId", productId),
                        kv("cacheName", PRODUCT_CARD),
                        ex);
            }
        }
        return toDto(saved);
    }

    Dtos.ProductDto findBySku(String sku) {
        String key = sku.toLowerCase();
        String raw = state.cacheEnabled() ? cache.getRaw(PRODUCT_BY_SKU, key) : null;
        if (NOT_FOUND.equals(raw)) {
            metrics.negativeCacheHit();
            if (products.findBySku(sku).isPresent()) {
                metrics.notFoundAfterCreate();
            }
            throw new ProductNotFoundException();
        }
        if (raw != null) {
            try {
                return cache.get(PRODUCT_BY_SKU, key, Dtos.ProductDto.class);
            } catch (CacheDeserializationException ex) {
                metrics.dbFallback(PRODUCT_BY_SKU, "deserialization");
            }
        }
        Optional<Product> found = products.findBySku(sku);
        if (found.isEmpty()) {
            if (state.negativeCachingEnabled()) {
                cache.setRaw(PRODUCT_BY_SKU, key, NOT_FOUND, state.productBySkuTtl());
            }
            throw new ProductNotFoundException();
        }
        Dtos.ProductDto dto = toDto(found.get());
        cache.set(PRODUCT_BY_SKU, key, dto, state.productBySkuTtl());
        return dto;
    }

    void writeLegacyProductCard(UUID productId) {
        Product product = products.findById(productId).orElseThrow(ProductNotFoundException::new);
        String legacyJson = """
                {"schemaVersion":1,"id":"%s","sku":"%s","name":"%s","state":"ACTIVE","version":%d}
                """.formatted(product.id, product.sku, product.name, product.version);
        cache.setRaw(PRODUCT_CARD, productId.toString(), legacyJson, state.productCardTtl());
    }

    Dtos.StaleCheckDto checkStale(UUID productId) {
        String raw = cache.getRaw(PRODUCT_CARD, productId.toString());
        if (raw == null) {
            return new Dtos.StaleCheckDto(productId, false, null, findVersion(productId));
        }
        try {
            Dtos.ProductCardCacheDto cached = cache.get(PRODUCT_CARD, productId.toString(), Dtos.ProductCardCacheDto.class);
            Long dbVersion = findVersion(productId);
            boolean stale = cached != null && dbVersion != null && cached.version() < dbVersion;
            if (stale) {
                metrics.staleRead(PRODUCT_CARD, "/api/admin/demo/check-stale/{productId}");
            }
            return new Dtos.StaleCheckDto(productId, stale, cached == null ? null : cached.version(), dbVersion);
        } catch (CacheDeserializationException ex) {
            metrics.deserializationError();
            return new Dtos.StaleCheckDto(productId, false, null, findVersion(productId));
        }
    }

    Map<String, Object> localCacheState() {
        return cache.localSnapshot(localProductCards.asMap());
    }

    void clearLocalCache() {
        localProductCards.invalidateAll();
    }

    private Dtos.ProductCardCacheDto loadProductCard(UUID productId) {
        Timer.Sample sample = metrics.start();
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

    private void detectStale(UUID productId, long cacheVersion, boolean local, String endpoint) {
        Long dbVersion = findVersion(productId);
        if (dbVersion != null && cacheVersion < dbVersion) {
            if (local) {
                metrics.localCacheStaleRead();
            } else {
                metrics.staleRead(PRODUCT_CARD, endpoint);
            }
            log.warn("cache_stale_read_detected {} {} {} {} {}",
                    kv("event", local ? "local_cache_stale_read_detected" : "cache_stale_read_detected"),
                    kv("productId", productId),
                    kv("cacheVersion", cacheVersion),
                    kv("dbVersion", dbVersion),
                    kv("cacheName", local ? "product-card-local" : PRODUCT_CARD));
        }
    }

    private Long findVersion(UUID productId) {
        return products.findById(productId).map(product -> product.version).orElse(null);
    }

    private Dtos.ProductDto toDto(Product product) {
        return new Dtos.ProductDto(
                product.id,
                product.sku,
                product.name,
                product.description,
                product.price,
                product.status,
                product.version,
                product.updatedAt
        );
    }
}

class ProductNotFoundException extends RuntimeException {
}
