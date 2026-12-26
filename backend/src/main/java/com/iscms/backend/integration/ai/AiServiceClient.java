package com.iscms.backend.integration.ai;

import com.iscms.backend.common.exception.AppException;
import com.iscms.backend.common.exception.ErrorCode;
import com.iscms.backend.integration.ai.dto.AiDtos;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

@Component
@Slf4j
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

    public AiDtos.ForecastResult forecast(AiDtos.FastApiForecastRequest request) {
        return postForObject("/internal/v1/forecast", request, AiDtos.ForecastResult.class);
    }

    public AiDtos.ReorderResult reorderRecommendations(AiDtos.FastApiReorderRequest request) {
        return postForObject("/internal/v1/reorder", request, AiDtos.ReorderResult.class);
    }

    public AiDtos.AnomalyResult detectAnomalies(AiDtos.FastApiAnomalyRequest request) {
        return postForObject("/internal/v1/anomaly-detection", request, AiDtos.AnomalyResult.class);
    }

    public AiDtos.AssistantResult askAssistant(AiDtos.FastApiAssistantRequest request) {
        return postForObject("/internal/v1/chat", request, AiDtos.AssistantResult.class);
    }

    public AiDtos.ExpiryRiskResult analyzeExpiryRisk(AiDtos.FastApiExpiryRiskRequest request) {
        return postForObject("/internal/v1/expiry-risk", request, AiDtos.ExpiryRiskResult.class);
    }

    public AiDtos.RebalancingResult suggestRebalancing(AiDtos.FastApiRebalancingRequest request) {
        return postForObject("/internal/v1/rebalancing", request, AiDtos.RebalancingResult.class);
    }

    public AiDtos.SupplierScorecardResult evaluateSuppliers(AiDtos.FastApiSupplierScorecardRequest request) {
        return postForObject("/internal/v1/supplier-scorecard", request, AiDtos.SupplierScorecardResult.class);
    }

    public AiDtos.AbcXyzResult computeAbcXyz(AiDtos.FastApiAbcXyzRequest request) {
        return postForObject("/internal/v1/abc-xyz", request, AiDtos.AbcXyzResult.class);
    }

    public AiDtos.WhatIfResult simulateWhatIf(AiDtos.FastApiWhatIfRequest request) {
        return postForObject("/internal/v1/what-if", request, AiDtos.WhatIfResult.class);
    }

    public AiDtos.ShrinkageAuditResult analyzeShrinkage(AiDtos.FastApiShrinkageAuditRequest request) {
        return postForObject("/internal/v1/shrinkage-audit", request, AiDtos.ShrinkageAuditResult.class);
    }

    public AiDtos.ExecutiveBriefingResult generateBriefing(AiDtos.FastApiExecutiveBriefingRequest request) {
        return postForObject("/internal/v1/briefing", request, AiDtos.ExecutiveBriefingResult.class);
    }

    public AiDtos.ReceiptOcrResult parseReceiptDocument(AiDtos.FastApiReceiptOcrRequest request) {
        return postForObject("/internal/v1/ocr-receipt", request, AiDtos.ReceiptOcrResult.class);
    }

    private <T> T postForObject(String path, Object body, Class<T> responseType) {
        try {
            T result = aiServiceRestClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(responseType);
            if (result == null) {
                throw new AppException(ErrorCode.AI_SERVICE_UNAVAILABLE, "AI service returned empty response");
            }
            return result;
        } catch (RestClientException ex) {
            log.warn("AI service call to {} failed: {}", path, ex.getMessage());
            throw new AppException(ErrorCode.AI_SERVICE_UNAVAILABLE, "AI service is currently unavailable or timed out");
        }
    }
}
