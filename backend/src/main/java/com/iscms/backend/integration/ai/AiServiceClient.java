package com.iscms.backend.integration.ai;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class AiServiceClient {

    private final RestClient aiServiceRestClient;

    public AiServiceClient(RestClient aiServiceRestClient) {
        this.aiServiceRestClient = aiServiceRestClient;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> checkHealth() {
        return aiServiceRestClient.get()
                .uri("/api/v1/health")
                .retrieve()
                .body(Map.class);
    }
}
