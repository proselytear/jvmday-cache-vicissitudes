package com.proselyte.cachelab;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cache-lab")
public record CacheLabProperties(
        String instanceId,
        Demo demo,
        Cache cache
) {
    public record Demo(
            String defaultScenario,
            long productCardDbDelayMs,
            long catalogPageDbDelayMs,
            long accountDbDelayMs,
            boolean enableDbDelay
    ) {
    }

    public record Cache(
            String prefixVersion,
            Duration productCardTtl,
            Duration catalogPageTtl,
            Duration productBySkuTtl,
            Duration accountViewTtl,
            int ttlJitterPercent
    ) {
    }
}
