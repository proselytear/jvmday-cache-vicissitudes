package com.proselyte.cachelab;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.time.Duration;
import java.util.Set;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.cache.BatchStrategies;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@Configuration
@EnableCaching
class CacheConfiguration {

    @Bean
    ObjectMapper legacyPayloadObjectMapper() {
        return new ObjectMapper()
                .findAndRegisterModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Bean
    @Primary
    RedisCacheManager cacheManager(
            RedisConnectionFactory connectionFactory,
            CacheLabProperties properties
    ) {
        RedisCacheWriter writer = RedisCacheWriter.nonLockingRedisCacheWriter(
                connectionFactory,
                BatchStrategies.scan(1000)
        );
        return cacheManager(writer, properties, true);
    }

    @Bean("immediateCacheManager")
    RedisCacheManager immediateCacheManager(
            RedisConnectionFactory connectionFactory,
            CacheLabProperties properties
    ) {
        RedisCacheWriter writer = RedisCacheWriter.nonLockingRedisCacheWriter(
                connectionFactory,
                BatchStrategies.scan(1000)
        );
        return cacheManager(writer, properties, false);
    }

    @Bean("lockingCacheManager")
    RedisCacheManager lockingCacheManager(
            RedisConnectionFactory connectionFactory,
            CacheLabProperties properties
    ) {
        RedisCacheWriter writer = RedisCacheWriter.lockingRedisCacheWriter(
                connectionFactory,
                BatchStrategies.scan(1000)
        );
        return cacheManager(writer, properties, false);
    }

    private RedisCacheManager cacheManager(
            RedisCacheWriter writer,
            CacheLabProperties properties,
            boolean transactionAware
    ) {
        RedisCacheConfiguration defaults = defaults(properties);
        RedisCacheManager.RedisCacheManagerBuilder builder = RedisCacheManager.builder(writer)
                .cacheDefaults(defaults)
                .enableStatistics()
                .initialCacheNames(Set.of(
                        "product-card",
                        "catalog-page",
                        "product-by-sku",
                        "account-view",
                        "account-data",
                        "catalog-sync-false",
                        "catalog-sync-true",
                        "catalog-locking-sync"
                ))
                .withCacheConfiguration("product-card", defaults.entryTtl(properties.cache().productCardTtl()))
                .withCacheConfiguration("catalog-page", defaults.entryTtl(properties.cache().catalogPageTtl()))
                .withCacheConfiguration("product-by-sku", defaults.entryTtl(properties.cache().productBySkuTtl()))
                .withCacheConfiguration("account-view", defaults.entryTtl(properties.cache().accountViewTtl()))
                .withCacheConfiguration("account-data", defaults.entryTtl(properties.cache().accountViewTtl()))
                .withCacheConfiguration("catalog-sync-false", defaults.entryTtl(properties.cache().catalogPageTtl()))
                .withCacheConfiguration("catalog-sync-true", defaults.entryTtl(properties.cache().catalogPageTtl()))
                .withCacheConfiguration("catalog-locking-sync", defaults.entryTtl(properties.cache().catalogPageTtl()));
        if (transactionAware) {
            builder.transactionAware();
        }
        return builder.build();
    }

    private RedisCacheConfiguration defaults(CacheLabProperties properties) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .computePrefixWith(cacheName -> "cache-lab::" + properties.cache().prefixVersion() + "::" + cacheName + "::")
                .serializeValuesWith(valueSerializationPair())
                .disableCachingNullValues();
    }

    RedisSerializationContext.SerializationPair<Object> valueSerializationPair() {
        return RedisSerializationContext.SerializationPair.fromSerializer(valueSerializer());
    }

    @Bean("cacheValueSerializer")
    RedisSerializer<Object> valueSerializer() {
        BasicPolymorphicTypeValidator typeValidator = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("com.proselyte.cachelab.Dtos$")
                .allowIfSubType(ProductStatus.class)
                .allowIfSubType(AccountStatus.class)
                .allowIfSubType(java.math.BigDecimal.class)
                .allowIfSubType(java.time.Instant.class)
                .allowIfSubType(java.util.UUID.class)
                .allowIfSubType("java.util.ImmutableCollections$")
                .allowIfSubType("java.util.ArrayList")
                .allowIfSubType("java.util.LinkedHashMap")
                .allowIfSubTypeIsArray()
                .build();
        return GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(typeValidator)
                .customize(builder -> builder.findAndAddModules())
                .build();
    }

    Duration jittered(Duration ttl, CacheLabProperties properties) {
        int jitterPercent = Math.max(0, properties.cache().ttlJitterPercent());
        if (jitterPercent == 0 || ttl.isZero() || ttl.isNegative()) {
            return ttl;
        }
        long millis = ttl.toMillis();
        long maxJitter = millis * jitterPercent / 100;
        long jitter = Math.floorMod(System.nanoTime(), maxJitter + 1);
        return Duration.ofMillis(millis + jitter);
    }
}
