package com.iscms.backend.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient aiServiceRestClient(AppProperties appProperties) {
        AppProperties.AiServiceProperties aiProps = appProperties.aiService();
        String baseUrl = aiProps != null && StringUtils.hasText(aiProps.baseUrl())
                ? aiProps.baseUrl() : "http://localhost:8000";
        int connectMs = aiProps != null && aiProps.connectTimeoutMs() != null && aiProps.connectTimeoutMs() > 0
                ? aiProps.connectTimeoutMs() : 3000;
        int readMs = aiProps != null && aiProps.readTimeoutMs() != null && aiProps.readTimeoutMs() > 0
                ? aiProps.readTimeoutMs() : 15000;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectMs);
        requestFactory.setReadTimeout(readMs);

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory);
        if (aiProps != null && StringUtils.hasText(aiProps.internalApiKey())) {
            builder.defaultHeader("X-Internal-API-Key", aiProps.internalApiKey().trim());
        }
        return builder.build();
    }
}
