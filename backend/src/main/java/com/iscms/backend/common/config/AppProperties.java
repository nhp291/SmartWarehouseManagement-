package com.iscms.backend.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        JwtProperties jwt,
        BootstrapProperties bootstrap,
        AiServiceProperties aiService,
        CorsProperties cors
) {
    public record JwtProperties(
            String secret,
            long accessExpirationMs,
            long refreshExpirationMs
    ) {}

    public record BootstrapProperties(AdminBootstrapProperties admin) {}

    public record AdminBootstrapProperties(
            String username,
            String email,
            String password
    ) {}

    public record AiServiceProperties(String baseUrl) {}

    public record CorsProperties(List<String> allowedOrigins) {}
}
