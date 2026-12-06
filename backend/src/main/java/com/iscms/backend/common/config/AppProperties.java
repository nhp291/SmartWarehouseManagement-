package com.iscms.backend.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        JwtProperties jwt,
        AiServiceProperties aiService,
        CorsProperties cors
) {
    public record JwtProperties(String secret, long expirationMs) {}

    public record AiServiceProperties(String baseUrl) {}

    public record CorsProperties(List<String> allowedOrigins) {}
}
