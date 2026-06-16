package com.proselyte.cachelab;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.time.Duration;
import java.util.Set;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

@Configuration
@EnableCaching
class CacheConfiguration {

    @Bean
    ObjectMapper cacheObjectMapper() {
        return new ObjectMapper()
                .findAndRegisterModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Bean
    RedisCacheManager cacheManager(
            RedisConnectionFactory connectionFactory,
            ObjectMapper objectMapper,
            CacheLabProperties properties
    ) {
        RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
                .computePrefixWith(cacheName -> "cache-lab::" + properties.cache().prefixVersion() + "::" + cacheName + "::")
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(
                                new GenericJackson2JsonRedisSerializer(objectMapper)
                        )
                )
                .disableCachingNullValues();

        return RedisCacheManager.builder(RedisCacheWriter.nonLockingRedisCacheWriter(connectionFactory))
                .cacheDefaults(defaults)
                .transactionAware()
                .enableStatistics()
                .initialCacheNames(Set.of("product-card", "catalog-page", "product-by-sku", "account-view"))
                .withCacheConfiguration("product-card", defaults.entryTtl(properties.cache().productCardTtl()))
                .withCacheConfiguration("catalog-page", defaults.entryTtl(properties.cache().catalogPageTtl()))
                .withCacheConfiguration("product-by-sku", defaults.entryTtl(properties.cache().productBySkuTtl()))
                .withCacheConfiguration("account-view", defaults.entryTtl(properties.cache().accountViewTtl()))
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
