package com.proselyte.cachelab;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Dtos {
    private Dtos() {
    }

    public record ProductCardDto(
            UUID id,
            String sku,
            String name,
            String description,
            BigDecimal price,
            ProductStatus status,
            long version,
            Instant updatedAt
    ) {
    }

    public record ProductCardCacheDto(
            UUID id,
            String sku,
            String name,
            String description,
            BigDecimal price,
            ProductStatus status,
            long version,
            Instant updatedAt,
            int schemaVersion
    ) {
        ProductCardDto toApi() {
            return new ProductCardDto(id, sku, name, description, price, status, version, updatedAt);
        }
    }

    public record ProductDto(
            UUID id,
            String sku,
            String name,
            String description,
            BigDecimal price,
            ProductStatus status,
            long version,
            Instant updatedAt
    ) {
    }

    public record CreateProductRequest(
            @NotBlank @Size(max = 128) String sku,
            @Size(max = 255) @Pattern(regexp = "(?s).*\\S.*") String name,
            @Size(max = 10_000) String description,
            @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal price
    ) {
    }

    public record UpdateProductRequest(
            @Size(max = 255) @Pattern(regexp = "(?s).*\\S.*") String name,
            @Size(max = 10_000) String description,
            @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal price,
            ProductStatus status
    ) {
    }

    public record CatalogItemDto(
            UUID id,
            String sku,
            String name,
            BigDecimal price,
            long version
    ) {
    }

    public record CatalogPageDto(
            int page,
            int size,
            List<CatalogItemDto> items,
            Instant generatedAt
    ) {
    }

    public record AccountViewDto(
            UUID id,
            String tenantId,
            String ownerUserId,
            BigDecimal balance,
            AccountStatus status,
            long version,
            Instant updatedAt
    ) {
    }

    public record PermissionRequest(
            @NotBlank @Size(max = 64) String userId,
            @NotBlank @Size(max = 64) String tenantId,
            @NotBlank @Size(max = 64) String role
    ) {
    }

    public record CacheValueDto(
            String cacheName,
            String key,
            String redisKey,
            String value
    ) {
    }

    public record DemoStateDto(
            String scenario,
            boolean cacheEnabled,
            boolean evictOnProductUpdate,
            boolean invalidationFailure,
            boolean negativeCachingEnabled,
            boolean negativeCacheInvalidationOnCreate,
            SecurityMode securityMode,
            boolean stampedeProtection,
            boolean controlledDbFallback,
            boolean localCacheEnabled,
            boolean versionFenceEnabled,
            RedisMode redisMode,
            String serializationReader,
            String instance,
            UUID knownProductId,
            UUID knownAccountId,
            Map<String, Long> delaysMs
    ) {
    }

    public record DemoVersionDto(
            String app,
            String javaVersion,
            String springBoot,
            String cachePrefixVersion,
            String instance
    ) {
    }

    public record StaleCheckDto(
            UUID productId,
            boolean stale,
            Long cacheVersion,
            Long dbVersion
    ) {
    }

    public record CacheRaceResultDto(
            boolean versionFenceEnabled,
            long readerLoadedVersion,
            long committedVersion,
            Long cachedVersion,
            boolean stale,
            boolean stalePutRejected
    ) {
    }

    public record DbProbeDto(
            long durationMs,
            int productCount,
            Instant observedAt
    ) {
    }

}
