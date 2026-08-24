package com.proselyte.cachelab;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "cache-lab")
public record CacheLabProperties(
        @NotBlank String instanceId,
        @NotNull @Valid Demo demo,
        @NotNull @Valid Cache cache,
        @NotNull @Valid Fallback fallback
) {
    public record Demo(
            @NotBlank String defaultScenario,
            @Min(0) @Max(10_000) long productCardDbDelayMs,
            @Min(0) @Max(10_000) long catalogPageDbDelayMs,
            @Min(0) @Max(10_000) long accountDbDelayMs,
            boolean enableDbDelay
    ) {
    }

    public record Cache(
            @NotBlank String prefixVersion,
            @NotNull Duration productCardTtl,
            @NotNull Duration catalogPageTtl,
            @NotNull Duration productBySkuTtl,
            @NotNull Duration accountViewTtl,
            @Min(0) @Max(100) int ttlJitterPercent
    ) {
    }

    public record Fallback(
            @Min(1) int maxConcurrentLoads,
            @Min(1) int maxLoadsPerSecond
    ) {
    }
}
