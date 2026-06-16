package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "cache-lab.demo.enable-db-delay=false",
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
}
