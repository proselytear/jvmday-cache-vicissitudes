package com.proselyte.cachelab;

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
            String sku,
            String name,
            String description,
            BigDecimal price
    ) {
    }

    public record UpdateProductRequest(
            String name,
            String description,
            BigDecimal price,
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
            String userId,
            String tenantId,
            String role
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
            SecurityMode securityMode,
            boolean stampedeProtection,
            boolean localCacheEnabled,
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
}
