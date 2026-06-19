package com.urlshortener.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rate-limit.url-create")
public record RateLimitProperties(
        int capacity,
        int refillTokens,
        long refillDurationMinutes
) {
}
