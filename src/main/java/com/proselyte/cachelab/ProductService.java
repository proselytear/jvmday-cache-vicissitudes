package com.proselyte.cachelab;

import static net.logstash.logback.argument.StructuredArguments.kv;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
    private final ProductCardCacheService productCards;
    private final CacheInvalidationOutboxService invalidationOutbox;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final DbFallbackGuard dbFallbackGuard;
    private final ObjectMapper legacyPayloadObjectMapper;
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
            ProductCardCacheService productCards,
            CacheInvalidationOutboxService invalidationOutbox,
            DemoStateService state,
            DemoMetrics metrics,
            DbFallbackGuard dbFallbackGuard,
            ObjectMapper legacyPayloadObjectMapper
    ) {
        this.products = products;
        this.prices = prices;
        this.inventory = inventory;
        this.cache = cache;
        this.productCards = productCards;
        this.invalidationOutbox = invalidationOutbox;
        this.state = state;
        this.metrics = metrics;
        this.dbFallbackGuard = dbFallbackGuard;
        this.legacyPayloadObjectMapper = legacyPayloadObjectMapper;
    }

    Dtos.ProductCardDto getProductCard(UUID productId) {
        if (!state.cacheEnabled()) {
            return productCards.loadDirect(productId).toApi();
        }
        if (state.localCacheEnabled()) {
            return getLocalProductCard(productId).toApi();
        }
        if (state.versionFenceEnabled()) {
            return getVersionFencedProductCard(productId).toApi();
        }
        return productCards.getProductCard(productId).toApi();
    }

    private Dtos.ProductCardCacheDto getLocalProductCard(UUID productId) {
        String key = productId.toString();
        Dtos.ProductCardCacheDto local = localProductCards.getIfPresent(key);
        if (local != null) {
            return local;
        }

        Dtos.ProductCardCacheDto cached = readProductCardCache(key);
        if (cached != null) {
            localProductCards.put(key, cached);
            return cached;
        }

        Dtos.ProductCardCacheDto loaded = productCards.loadForCacheMiss(productId);
        cache.set(PRODUCT_CARD, key, loaded, state.productCardTtl());
        localProductCards.put(key, loaded);
        return loaded;
    }

    private Dtos.ProductCardCacheDto getVersionFencedProductCard(UUID productId) {
        String key = productId.toString();
        Dtos.ProductCardCacheDto cached = readProductCardCache(key);
        if (cached != null) {
            return cached;
        }

        Dtos.ProductCardCacheDto loaded = productCards.loadForCacheMiss(productId);
        cache.setVersionFenced(
                PRODUCT_CARD,
                key,
                loaded,
                loaded.version(),
                state.productCardTtl()
        );
        return loaded;
    }

    private Dtos.ProductCardCacheDto readProductCardCache(String key) {
        try {
            Dtos.ProductCardCacheDto cached = cache.get(PRODUCT_CARD, key, Dtos.ProductCardCacheDto.class);
            if (cached != null) {
                if (cached.schemaVersion() < 2) {
                    throw new CacheDeserializationException(new IllegalStateException(
                            "Unsupported product-card cache schema v" + cached.schemaVersion()
                    ));
                }
                return cached;
            }
        } catch (CacheDeserializationException ex) {
            metrics.deserializationError();
            metrics.dbFallback(PRODUCT_CARD, "serialization");
            log.warn("cache_deserialization_failed {} {}",
                    kv("event", "cache_deserialization_failed"),
                    kv("cacheName", PRODUCT_CARD),
                    ex);
        }
        return null;
    }

    @Transactional
    Dtos.ProductDto createProduct(Dtos.CreateProductRequest request) {
        String sku = normalizeSku(request.sku());
        Product product = new Product(
                UUID.randomUUID(),
                sku,
                request.name() == null ? sku : request.name().strip(),
                request.description() == null ? "Created during demo" : request.description(),
                request.price() == null ? BigDecimal.TEN : request.price()
        );
        Product saved = products.save(product);
        prices.save(new ProductPrice(saved.id, saved.price));
        inventory.save(new ProductInventory(saved.id));
        if (state.negativeCacheInvalidationOnCreate()) {
            UUID outboxId = invalidationOutbox.enqueue(
                    PRODUCT_BY_SKU,
                    saved.sku,
                    null
            );
            afterCommit(() -> invalidationOutbox.processNow(outboxId));
        }
        return toDto(saved);
    }

    @Transactional
    Dtos.ProductDto updateProduct(UUID productId, Dtos.UpdateProductRequest request) {
        Product product = products.findById(productId).orElseThrow(ProductNotFoundException::new);
        product.update(request);
        Product saved = products.saveAndFlush(product);
        if (state.evictOnProductUpdate()) {
            UUID outboxId = invalidationOutbox.enqueueProductCard(
                    productId,
                    saved.version,
                    state.versionFenceEnabled()
            );
            afterCommit(() -> {
                try {
                    if (state.invalidationFailure()) {
                        metrics.cacheEvictionError(PRODUCT_CARD);
                        throw new CacheEvictionFailedException("Demo invalidation failure is enabled");
                    }
                    productCards.evictAfterCommit(productId);
                } catch (CacheEvictionFailedException ex) {
                    log.warn("cache_eviction_failed {} {} {}",
                            kv("event", "cache_eviction_failed"),
                            kv("productId", productId),
                            kv("cacheName", PRODUCT_CARD),
                            ex);
                }
                if (invalidationOutbox.processNow(outboxId)) {
                    metrics.invalidationLag(Duration.between(saved.updatedAt, Instant.now()).abs());
                }
            });
        }
        return toDto(saved);
    }

    Dtos.ProductDto findBySku(String sku) {
        String key = normalizeSku(sku);
        String raw = state.cacheEnabled() ? cache.getRaw(PRODUCT_BY_SKU, key) : null;
        if (NOT_FOUND.equals(raw)) {
            metrics.negativeCacheHit();
            if (!state.negativeCacheInvalidationOnCreate() && products.findBySku(key).isPresent()) {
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
        Optional<Product> found = state.cacheEnabled() && state.controlledDbFallback()
                ? dbFallbackGuard.execute(PRODUCT_BY_SKU, () -> products.findBySku(key))
                : products.findBySku(key);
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
        try {
            String legacyJson = legacyPayloadObjectMapper.writeValueAsString(Map.of(
                    "schemaVersion", 1,
                    "id", product.id,
                    "sku", product.sku,
                    "name", product.name,
                    "state", product.status,
                    "version", product.version
            ));
            cache.setRaw(PRODUCT_CARD, productId.toString(), legacyJson, state.productCardTtl());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize legacy product-card payload", ex);
        }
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

    Dtos.StaleCheckDto checkLocalStale(UUID productId) {
        Dtos.ProductCardCacheDto cached = localProductCards.getIfPresent(productId.toString());
        Long dbVersion = findVersion(productId);
        boolean stale = cached != null && dbVersion != null && cached.version() < dbVersion;
        if (stale) {
            metrics.localCacheStaleRead();
            log.warn("local_cache_stale_read_detected {} {} {} {} {}",
                    kv("event", "local_cache_stale_read_detected"),
                    kv("productId", productId),
                    kv("cacheVersion", cached.version()),
                    kv("dbVersion", dbVersion),
                    kv("cacheName", "product-card-local"));
        }
        return new Dtos.StaleCheckDto(
                productId,
                stale,
                cached == null ? null : cached.version(),
                dbVersion
        );
    }

    Map<String, Object> localCacheState() {
        return cache.localSnapshot(localProductCards.asMap());
    }

    void clearLocalCache() {
        localProductCards.invalidateAll();
    }

    Map<String, Object> prewarmProductCards(int requestedCount) {
        int count = Math.max(1, Math.min(requestedCount, 1000));
        Instant started = Instant.now();
        for (int index = 1; index <= count; index++) {
            UUID productId = UUID.fromString(
                    "00000000-0000-0000-0000-" + String.format("%012d", index)
            );
            getProductCard(productId);
        }
        return Map.of(
                "cacheName", PRODUCT_CARD,
                "warmed", count,
                "durationMs", Duration.between(started, Instant.now()).toMillis()
        );
    }

    private Long findVersion(UUID productId) {
        return products.findById(productId).map(product -> product.version).orElse(null);
    }

    private String normalizeSku(String sku) {
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("SKU must not be blank");
        }
        return sku.strip().toLowerCase(Locale.ROOT);
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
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
