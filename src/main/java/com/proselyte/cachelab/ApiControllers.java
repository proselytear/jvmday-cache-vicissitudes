package com.proselyte.cachelab;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.SpringBootVersion;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
class ProductController {
    private final ProductService products;

    ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping("/{productId}/card")
    Dtos.ProductCardDto card(@PathVariable UUID productId) {
        return products.getProductCard(productId);
    }

    @PatchMapping("/{productId}")
    Dtos.ProductDto patch(@PathVariable UUID productId, @Valid @RequestBody Dtos.UpdateProductRequest request) {
        return products.updateProduct(productId, request);
    }

    @PostMapping
    Dtos.ProductDto create(@Valid @RequestBody Dtos.CreateProductRequest request) {
        return products.createProduct(request);
    }

    @GetMapping("/by-sku/{sku}")
    Dtos.ProductDto bySku(@PathVariable String sku) {
        return products.findBySku(sku);
    }
}

@RestController
@RequestMapping("/api/catalog")
@Validated
class CatalogController {
    private final CatalogService catalog;
    private final StampedeExperimentService stampedeExperiments;

    CatalogController(CatalogService catalog, StampedeExperimentService stampedeExperiments) {
        this.catalog = catalog;
        this.stampedeExperiments = stampedeExperiments;
    }

    @GetMapping("/pages/{page}")
    Dtos.CatalogPageDto page(@PathVariable @Min(1) @Max(1000) int page) {
        return catalog.getCatalogPage(page);
    }

    @GetMapping("/experiments/{mode}/pages/{page}")
    Dtos.CatalogPageDto experiment(
            @PathVariable String mode,
            @PathVariable @Min(1) @Max(1000) int page
    ) {
        return switch (mode) {
            case "non-locking-sync-false" -> stampedeExperiments.nonLockingSyncFalse(page);
            case "non-locking-sync-true" -> stampedeExperiments.nonLockingSyncTrue(page);
            case "locking-sync-true" -> stampedeExperiments.lockingSyncTrue(page);
            case "per-key-guard" -> stampedeExperiments.customPerKeyGuard(page);
            default -> throw new IllegalArgumentException("Unknown stampede experiment mode: " + mode);
        };
    }
}

@RestController
@RequestMapping("/api/accounts")
@Validated
class AccountController {
    private final AccountService accounts;

    AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/{accountId}")
    Dtos.AccountViewDto account(
            @PathVariable UUID accountId,
            @RequestHeader("X-User-Id") @NotBlank @Size(max = 64) String userId,
            @RequestHeader("X-Tenant-Id") @NotBlank @Size(max = 64) String tenantId,
            @RequestHeader("X-Role") @NotBlank @Size(max = 64) String role
    ) {
        return accounts.getAccount(userId, tenantId, role, accountId);
    }

    @PostMapping("/{accountId}/grant")
    ResponseEntity<Void> grant(@PathVariable UUID accountId, @Valid @RequestBody Dtos.PermissionRequest request) {
        accounts.grant(accountId, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{accountId}/revoke")
    ResponseEntity<Void> revoke(@PathVariable UUID accountId, @Valid @RequestBody Dtos.PermissionRequest request) {
        accounts.revoke(accountId, request);
        return ResponseEntity.noContent().build();
    }
}

@RestController
@RequestMapping("/api/admin")
@Validated
class AdminController {
    private final DemoStateService state;
    private final CacheSupport cache;
    private final ProductService products;
    private final ProductCardCacheService productCards;
    private final CacheAsideRaceDemoService cacheRace;
    private final CacheInvalidationOutboxService invalidationOutbox;
    private final CacheRepairQueue repairs;
    private final DemoSeedService seed;
    private final DatabaseProbeService databaseProbe;
    private final CacheLabProperties properties;

    AdminController(
            DemoStateService state,
            CacheSupport cache,
            ProductService products,
            ProductCardCacheService productCards,
            CacheAsideRaceDemoService cacheRace,
            CacheInvalidationOutboxService invalidationOutbox,
            CacheRepairQueue repairs,
            DemoSeedService seed,
            DatabaseProbeService databaseProbe,
            CacheLabProperties properties
    ) {
        this.state = state;
        this.cache = cache;
        this.products = products;
        this.productCards = productCards;
        this.cacheRace = cacheRace;
        this.invalidationOutbox = invalidationOutbox;
        this.repairs = repairs;
        this.seed = seed;
        this.databaseProbe = databaseProbe;
        this.properties = properties;
    }

    @PostMapping("/demo/reset")
    Dtos.DemoStateDto reset() {
        state.reset();
        products.clearLocalCache();
        repairs.clear();
        invalidationOutbox.clear();
        seed.resetData();
        cache.clearLabKeys();
        return state.snapshot();
    }

    @PostMapping("/demo/seed")
    Dtos.DemoStateDto seed() {
        seed.ensureSeedData();
        return state.snapshot();
    }

    @PostMapping("/demo/scenario/{scenario}")
    Dtos.DemoStateDto scenario(@PathVariable String scenario) {
        state.applyScenario(scenario);
        return state.snapshot();
    }

    @PostMapping("/demo/db-delay")
    Dtos.DemoStateDto dbDelay(
            @RequestParam String scenario,
            @RequestParam @Min(0) @Max(10_000) long ms
    ) {
        state.setDelay(scenario, ms);
        return state.snapshot();
    }

    @GetMapping("/demo/db-probe")
    Dtos.DbProbeDto dbProbe() {
        return databaseProbe.probe();
    }

    @PostMapping("/cache/warm")
    Dtos.ProductCardDto warm() {
        return products.getProductCard(DemoStateService.KNOWN_PRODUCT_ID);
    }

    @PostMapping("/cache/prewarm-product-cards")
    Map<String, Object> prewarmProductCards(
            @RequestParam(defaultValue = "100") @Min(1) @Max(1000) int count
    ) {
        return products.prewarmProductCards(count);
    }

    @PostMapping("/cache/clear")
    Map<String, Object> clear() {
        long deleted = cache.clearLabKeys();
        products.clearLocalCache();
        return Map.of("deleted", deleted);
    }

    @PostMapping("/cache/clear-product-cards")
    ResponseEntity<Void> clearProductCards() {
        productCards.clearAll();
        products.clearLocalCache();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/cache/evict/{cacheName}")
    Map<String, Object> evictCache(@PathVariable String cacheName) {
        long deleted = cache.clearCacheKeys(cacheName);
        return Map.of("cacheName", cacheName, "deleted", deleted);
    }

    @PostMapping("/cache/evict/{cacheName}/{key}")
    ResponseEntity<Void> evictKey(@PathVariable String cacheName, @PathVariable String key) {
        cache.evict(cacheName, key);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/demo/redis-mode")
    Dtos.DemoStateDto redisMode(@RequestParam String mode) {
        state.redisMode(RedisMode.valueOf(mode.toUpperCase(Locale.ROOT).replace('-', '_')));
        return state.snapshot();
    }

    @PostMapping("/demo/invalidation-failure")
    Dtos.DemoStateDto invalidationFailure(@RequestParam boolean enabled) {
        state.invalidationFailure(enabled);
        return state.snapshot();
    }

    @PostMapping("/demo/write-v1-cache/{productId}")
    ResponseEntity<Void> writeV1(@PathVariable UUID productId) {
        products.writeLegacyProductCard(productId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/demo/state")
    Dtos.DemoStateDto state() {
        return state.snapshot();
    }

    @GetMapping("/demo/version")
    Dtos.DemoVersionDto version() {
        return new Dtos.DemoVersionDto(
                "cache-vicissitudes-lab",
                Runtime.version().toString(),
                SpringBootVersion.getVersion(),
                properties.cache().prefixVersion(),
                properties.instanceId()
        );
    }

    @GetMapping("/demo/local-cache-state")
    Map<String, Object> localCacheState() {
        return products.localCacheState();
    }

    @GetMapping("/demo/cache-value/{cacheName}/{key}")
    Dtos.CacheValueDto cacheValue(@PathVariable String cacheName, @PathVariable String key) {
        return new Dtos.CacheValueDto(cacheName, key, cache.redisKey(cacheName, key), cache.getRaw(cacheName, key));
    }

    @GetMapping("/demo/check-stale/{productId}")
    Dtos.StaleCheckDto checkStale(@PathVariable UUID productId) {
        return products.checkStale(productId);
    }

    @GetMapping("/demo/check-local-stale/{productId}")
    Dtos.StaleCheckDto checkLocalStale(@PathVariable UUID productId) {
        return products.checkLocalStale(productId);
    }

    @PostMapping("/demo/cache-aside-race")
    Dtos.CacheRaceResultDto cacheAsideRace(@RequestParam(defaultValue = "false") boolean versionFence) {
        return cacheRace.run(versionFence);
    }

    @GetMapping("/demo/cache-repairs")
    List<CacheRepairQueue.CacheRepair> cacheRepairs() {
        return repairs.snapshot();
    }

    @GetMapping("/demo/outbox")
    Map<String, Object> invalidationOutbox() {
        return Map.of("pending", invalidationOutbox.pendingCount());
    }

    @PostMapping("/demo/outbox/retry")
    Map<String, Object> retryInvalidationOutbox() {
        invalidationOutbox.retryPending();
        return Map.of("pending", invalidationOutbox.pendingCount());
    }
}

@Service
class DemoSeedService {
    private final ProductRepository products;
    private final ProductPriceRepository prices;
    private final ProductInventoryRepository inventory;
    private final AccountRepository accounts;
    private final AccountPermissionRepository permissions;

    DemoSeedService(
            ProductRepository products,
            ProductPriceRepository prices,
            ProductInventoryRepository inventory,
            AccountRepository accounts,
            AccountPermissionRepository permissions
    ) {
        this.products = products;
        this.prices = prices;
        this.inventory = inventory;
        this.accounts = accounts;
        this.permissions = permissions;
    }

    @Transactional
    void ensureSeedData() {
        products.findById(DemoStateService.KNOWN_PRODUCT_ID).orElseGet(() -> {
            Product product = new Product(
                    DemoStateService.KNOWN_PRODUCT_ID,
                    "sku-0001",
                    "Product 1",
                    "Demo product used for cache-vicissitudes load scenarios",
                    BigDecimal.valueOf(10.10)
            );
            products.save(product);
            prices.save(new ProductPrice(product.id, product.price));
            inventory.save(new ProductInventory(product.id));
            return product;
        });
        accounts.findById(DemoStateService.KNOWN_ACCOUNT_ID).orElseGet(() -> accounts.save(new Account(
                DemoStateService.KNOWN_ACCOUNT_ID,
                "tenant-1",
                "user-a",
                BigDecimal.valueOf(125000)
        )));
        if (!permissions.existsByAccountIdAndUserIdAndTenantIdAndRole(
                DemoStateService.KNOWN_ACCOUNT_ID,
                "user-a",
                "tenant-1",
                "MANAGER"
        )) {
            permissions.save(new AccountPermission(DemoStateService.KNOWN_ACCOUNT_ID, "user-a", "tenant-1", "MANAGER"));
        }
    }

    @Transactional
    void resetData() {
        ensureSeedData();
        products.findById(DemoStateService.KNOWN_PRODUCT_ID).ifPresent(product -> {
            product.name = "Product 1";
            product.description = "Demo product used for cache-vicissitudes load scenarios";
            product.price = BigDecimal.valueOf(10.10);
            product.status = ProductStatus.ACTIVE;
            product.updatedAt = Instant.now();
            products.save(product);
        });
    }
}
