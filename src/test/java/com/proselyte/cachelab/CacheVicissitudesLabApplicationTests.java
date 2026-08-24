package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "cache-lab.demo.enable-db-delay=false",
        "cache-lab.invalidation.retry-enabled=false",
        "management.tracing.sampling.probability=0"
})
class CacheVicissitudesLabApplicationTests {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("cachelab")
            .withUsername("cachelab")
            .withPassword("cachelab");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7.4-alpine")
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @LocalServerPort
    int port;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    MeterRegistry meterRegistry;

    @Autowired
    CacheSupport cacheSupport;

    @Autowired
    StringRedisTemplate redisTemplate;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void productCardEndpointAndPrometheusMetricsWork() throws Exception {
        HttpResponse<String> response = get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card");

        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value());
        Dtos.ProductCardDto body = read(response, Dtos.ProductCardDto.class);
        assertThat(body.sku()).isEqualTo("sku-0001");

        String metrics = get("/actuator/prometheus").body();
        assertThat(metrics).contains("cache_demo_cold_cache_rebuilds_total");
        assertThat(metrics).contains("http_server_requests");
    }

    @Test
    void cacheableHitDoesNotInvokeProductCardLoaderAgain() throws Exception {
        post("/api/admin/demo/reset", "");
        post("/api/admin/demo/scenario/01-cacheable-happy-path", "");
        post("/api/admin/cache/clear", "");
        double before = productCardLoaderCount();

        HttpResponse<String> first = get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card");
        HttpResponse<String> second = get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card");

        assertThat(first.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(second.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(productCardLoaderCount() - before).isEqualTo(1.0);
    }

    @Test
    void staleDataBugIsReproducibleWhenEvictionIsDisabled() throws Exception {
        post("/api/admin/demo/scenario/03-stale-data-bug", "");
        post("/api/admin/cache/clear", "");

        Dtos.ProductCardDto before = read(get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card"), Dtos.ProductCardDto.class);

        Dtos.UpdateProductRequest update = new Dtos.UpdateProductRequest(
                "Product stale test",
                null,
                BigDecimal.valueOf(99.99),
                null
        );
        patch("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID, objectMapper.writeValueAsString(update));

        Dtos.ProductCardDto after = read(get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card"), Dtos.ProductCardDto.class);
        Dtos.StaleCheckDto stale = read(get("/api/admin/demo/check-stale/" + DemoStateService.KNOWN_PRODUCT_ID), Dtos.StaleCheckDto.class);

        assertThat(after.version()).isEqualTo(before.version());
        assertThat(stale.stale()).isTrue();
    }

    @Test
    void afterCommitEvictionReturnsFreshProduct() throws Exception {
        post("/api/admin/demo/reset", "");
        post("/api/admin/demo/scenario/04-stale-data-fixed", "");
        post("/api/admin/cache/clear", "");
        Dtos.ProductCardDto before = read(
                get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card"),
                Dtos.ProductCardDto.class
        );

        Dtos.UpdateProductRequest update = new Dtos.UpdateProductRequest(
                "After commit fresh",
                null,
                null,
                null
        );
        patch("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID, objectMapper.writeValueAsString(update));

        Dtos.ProductCardDto after = read(
                get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card"),
                Dtos.ProductCardDto.class
        );
        Dtos.StaleCheckDto stale = read(
                get("/api/admin/demo/check-stale/" + DemoStateService.KNOWN_PRODUCT_ID),
                Dtos.StaleCheckDto.class
        );
        assertThat(after.version()).isEqualTo(before.version() + 1);
        assertThat(after.name()).isEqualTo("After commit fresh");
        assertThat(stale.stale()).isFalse();
    }

    @Test
    void negativeCacheEntryIsInvalidatedWhenProductIsCreated() throws Exception {
        post("/api/admin/demo/reset", "");
        post("/api/admin/demo/scenario/15-final-reference", "");
        post("/api/admin/cache/clear", "");
        String sku = "created-after-not-found-" + UUID.randomUUID();

        HttpResponse<String> missing = get("/api/products/by-sku/" + sku);
        assertThat(missing.statusCode()).isEqualTo(HttpStatus.NOT_FOUND.value());

        HttpResponse<String> created = post(
                "/api/products",
                objectMapper.writeValueAsString(Map.of(
                        "sku", sku,
                        "name", "Created after cached 404",
                        "price", 42.42
                ))
        );
        assertThat(created.statusCode()).isEqualTo(HttpStatus.OK.value());

        HttpResponse<String> found = get("/api/products/by-sku/" + sku);
        assertThat(found.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(read(found, Dtos.ProductDto.class).sku()).isEqualTo(sku);
    }

    @Test
    void failedEvictionStaysInOutboxUntilRepairSucceeds() throws Exception {
        post("/api/admin/demo/reset", "");
        post("/api/admin/demo/scenario/05-cache-aside-failure", "");
        post("/api/admin/cache/clear", "");
        Dtos.ProductCardDto before = read(
                get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card"),
                Dtos.ProductCardDto.class
        );
        String cachedBefore = cachedProductCard();
        assertThat(cachedBefore).isNotBlank();
        patch(
                "/api/products/" + DemoStateService.KNOWN_PRODUCT_ID,
                objectMapper.writeValueAsString(new Dtos.UpdateProductRequest(
                        "Repair from outbox",
                        null,
                        null,
                        null
                ))
        );
        assertThat(cachedProductCard()).isEqualTo(cachedBefore);

        Dtos.ProductCardDto stale = read(
                get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card"),
                Dtos.ProductCardDto.class
        );
        assertThat(stale.version()).isEqualTo(before.version());
        assertThat(outboxPending()).isGreaterThanOrEqualTo(1);

        post("/api/admin/demo/invalidation-failure?enabled=false", "");
        post("/api/admin/demo/outbox/retry", "");

        Dtos.ProductCardDto repaired = read(
                get("/api/products/" + DemoStateService.KNOWN_PRODUCT_ID + "/card"),
                Dtos.ProductCardDto.class
        );
        assertThat(outboxPending()).isZero();
        assertThat(repaired.version()).isGreaterThan(before.version());
        assertThat(repaired.name()).isEqualTo("Repair from outbox");
    }

    @Test
    void versionFenceRejectsStaleCacheAsideRepopulation() throws Exception {
        post("/api/admin/demo/reset", "");

        Dtos.CacheRaceResultDto unsafe = read(
                post("/api/admin/demo/cache-aside-race?versionFence=false", ""),
                Dtos.CacheRaceResultDto.class
        );
        Dtos.CacheRaceResultDto guarded = read(
                post("/api/admin/demo/cache-aside-race?versionFence=true", ""),
                Dtos.CacheRaceResultDto.class
        );

        assertThat(unsafe.stale()).isTrue();
        assertThat(unsafe.cachedVersion()).isEqualTo(unsafe.readerLoadedVersion());
        assertThat(guarded.stale()).isFalse();
        assertThat(guarded.stalePutRejected()).isTrue();
        assertThat(guarded.cachedVersion()).isNull();
    }

    @Test
    void olderOutboxEventCannotUndoANewerGeneration() throws Exception {
        post("/api/admin/demo/reset", "");
        String key = UUID.randomUUID().toString();

        cacheSupport.advanceGeneration("product-card", key, 3);
        redisTemplate.opsForValue().set(cacheSupport.redisKey("product-card", key), "fresh-value");
        cacheSupport.advanceGeneration("product-card", key, 2);

        assertThat(cacheSupport.getRaw("product-card", key)).isEqualTo("fresh-value");
    }

    @Test
    void accountCacheKeyBugCanReturnCachedAccountToUnauthorizedUser() throws Exception {
        post("/api/admin/demo/scenario/07-cache-key-security-bug", "");
        post("/api/admin/cache/clear", "");

        HttpResponse<String> first = get("/api/accounts/" + DemoStateService.KNOWN_ACCOUNT_ID, headers("user-a", "tenant-1", "MANAGER"));
        assertThat(first.statusCode()).isEqualTo(HttpStatus.OK.value());

        HttpResponse<String> second = get("/api/accounts/" + DemoStateService.KNOWN_ACCOUNT_ID, headers("user-b", "tenant-1", "MANAGER"));

        assertThat(second.statusCode()).isEqualTo(HttpStatus.OK.value());
        Dtos.AccountViewDto body = read(second, Dtos.AccountViewDto.class);
        assertThat(body.id()).isEqualTo(DemoStateService.KNOWN_ACCOUNT_ID);
    }

    @Test
    void safeAccountScenarioRejectsUnauthorizedUser() throws Exception {
        post("/api/admin/demo/scenario/08-cache-key-safe-cardinality-tradeoff", "");
        post("/api/admin/cache/clear", "");

        HttpResponse<String> response = get("/api/accounts/" + DemoStateService.KNOWN_ACCOUNT_ID, headers("user-b", "tenant-1", "MANAGER"));

        assertThat(response.statusCode()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    @Test
    void unknownScenarioReturnsBadRequestInsteadOfChangingTheDemo() throws Exception {
        HttpResponse<String> response = post("/api/admin/demo/scenario/unknown", "");

        assertThat(response.statusCode()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(response.body()).contains("Unknown demo scenario");
    }

    @Test
    void manualEvictionReportsFailure() throws Exception {
        post("/api/admin/demo/reset", "");
        post("/api/admin/demo/invalidation-failure?enabled=true", "");
        try {
            HttpResponse<String> response = post(
                    "/api/admin/cache/evict/product-card/" + DemoStateService.KNOWN_PRODUCT_ID,
                    ""
            );

            assertThat(response.statusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
            assertThat(response.body()).contains("cache_eviction_failed");
        } finally {
            post("/api/admin/demo/invalidation-failure?enabled=false", "");
        }
    }

    @Test
    void productSkuIsNormalizedAtWriteAndReadBoundaries() throws Exception {
        String requestedSku = "SKU-CASE-" + UUID.randomUUID();
        HttpResponse<String> created = post(
                "/api/products",
                objectMapper.writeValueAsString(Map.of("sku", requestedSku, "name", "Case test"))
        );

        assertThat(created.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(read(created, Dtos.ProductDto.class).sku()).isEqualTo(requestedSku.toLowerCase(Locale.ROOT));
        assertThat(get("/api/products/by-sku/" + requestedSku).statusCode()).isEqualTo(HttpStatus.OK.value());
    }

    @Test
    void blankSkuIsRejectedBeforePersistence() throws Exception {
        HttpResponse<String> response = post("/api/products", "{\"sku\":\"   \"}");

        assertThat(response.statusCode()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(response.body()).contains("validation_failed");
    }

    @Test
    void blankProductNameIsRejectedOnUpdate() throws Exception {
        HttpResponse<String> response = patch(
                "/api/products/" + DemoStateService.KNOWN_PRODUCT_ID,
                "{\"name\":\"   \"}"
        );

        assertThat(response.statusCode()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(response.body()).contains("validation_failed");
    }

    private HttpResponse<String> get(String path) throws Exception {
        return get(path, Map.of());
    }

    private HttpResponse<String> get(String path, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path)).GET();
        headers.forEach(builder::header);
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return sendWithBody(HttpMethod.POST, path, body);
    }

    private HttpResponse<String> patch(String path, String body) throws Exception {
        return sendWithBody(HttpMethod.PATCH, path, body);
    }

    private HttpResponse<String> sendWithBody(HttpMethod method, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .method(method.name(), HttpRequest.BodyPublishers.ofString(body == null ? "" : body))
                .header("Content-Type", "application/json")
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private <T> T read(HttpResponse<String> response, Class<T> type) throws Exception {
        return objectMapper.readValue(response.body(), type);
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private Map<String, String> headers(String userId, String tenantId, String role) {
        return Map.of(
                "X-User-Id", userId,
                "X-Tenant-Id", tenantId,
                "X-Role", role
        );
    }

    private double productCardLoaderCount() {
        return meterRegistry.find("cache_demo_cache_loader_invocations")
                .tag("cache_name", "product-card")
                .tag("scenario", "product-card")
                .counters()
                .stream()
                .mapToDouble(counter -> counter.count())
                .sum();
    }

    private long outboxPending() throws Exception {
        HttpResponse<String> response = get("/api/admin/demo/outbox");
        return objectMapper.readTree(response.body()).path("pending").asLong();
    }

    private String cachedProductCard() throws Exception {
        HttpResponse<String> response = get(
                "/api/admin/demo/cache-value/product-card/" + DemoStateService.KNOWN_PRODUCT_ID
        );
        return objectMapper.readTree(response.body()).path("value").textValue();
    }
}
