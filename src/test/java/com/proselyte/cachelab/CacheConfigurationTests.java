package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.RedisSerializer;

class CacheConfigurationTests {

    private final CacheConfiguration configuration = new CacheConfiguration();

    @Test
    void jitterKeepsTtlInsideConfiguredUpperBound() {
        Duration ttl = Duration.ofSeconds(10);
        CacheLabProperties properties = properties(15);

        Duration jittered = configuration.jittered(ttl, properties);

        assertThat(jittered).isGreaterThanOrEqualTo(ttl);
        assertThat(jittered).isLessThanOrEqualTo(Duration.ofMillis(11_500));
    }

    @Test
    void zeroJitterLeavesTtlUnchanged() {
        Duration ttl = Duration.ofSeconds(30);

        assertThat(configuration.jittered(ttl, properties(0))).isEqualTo(ttl);
    }

    @Test
    void redisCacheValueSerializerRoundTripsTypedDto() {
        RedisSerializer<Object> serializer = configuration.valueSerializer();
        Dtos.ProductCardCacheDto dto = new Dtos.ProductCardCacheDto(
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "SKU-1",
                "Demo product",
                "Cached product card",
                new BigDecimal("42.99"),
                ProductStatus.ACTIVE,
                7,
                Instant.parse("2026-06-17T08:00:00Z"),
                2
        );

        Object deserialized = serializer.deserialize(serializer.serialize(dto));

        assertThat(deserialized).isEqualTo(dto);
    }

    @Test
    void redisCacheValueSerializerRoundTripsCatalogWithImmutableList() {
        RedisSerializer<Object> serializer = configuration.valueSerializer();
        Dtos.CatalogPageDto dto = new Dtos.CatalogPageDto(
                1,
                20,
                List.of(new Dtos.CatalogItemDto(
                        UUID.fromString("00000000-0000-0000-0000-000000000001"),
                        "SKU-1",
                        "Demo product",
                        new BigDecimal("42.99"),
                        7
                )),
                Instant.parse("2026-06-17T08:00:00Z")
        );

        Object deserialized = serializer.deserialize(serializer.serialize(dto));

        assertThat(deserialized).isEqualTo(dto);
    }

    @Test
    void redisCacheValueSerializerRejectsApplicationTypesOutsideCacheDtos() {
        RedisSerializer<Object> serializer = configuration.valueSerializer();
        byte[] serialized = serializer.serialize(new UnexpectedPayload("must not be accepted"));

        assertThatThrownBy(() -> serializer.deserialize(serialized))
                .isInstanceOf(RuntimeException.class);
    }

    private CacheLabProperties properties(int jitterPercent) {
        return new CacheLabProperties(
                "test-instance",
                new CacheLabProperties.Demo("final-reference", 80, 300, 50, false),
                new CacheLabProperties.Cache("v3", Duration.ofSeconds(30), Duration.ofSeconds(30), Duration.ofSeconds(15), Duration.ofSeconds(60), jitterPercent),
                new CacheLabProperties.Fallback(4, 20)
        );
    }

    private record UnexpectedPayload(String value) {
    }
}
