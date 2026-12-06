package com.iscms.backend.common.health;

import com.iscms.backend.integration.ai.AiServiceClient;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class SystemHealthController {

    private final JdbcTemplate jdbcTemplate;
    private final AiServiceClient aiServiceClient;

    public SystemHealthController(JdbcTemplate jdbcTemplate, AiServiceClient aiServiceClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.aiServiceClient = aiServiceClient;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "iscms-backend");
        response.put("status", "UP");
        response.put("database", checkDatabase());
        response.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/ecosystem")
    public ResponseEntity<Map<String, Object>> ecosystemHealth() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "iscms-backend");
        response.put("status", "UP");
        response.put("database", checkDatabase());
        response.put("aiService", checkAiService());
        response.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(response);
    }

    private Map<String, Object> checkDatabase() {
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return Map.of("status", (result != null && result == 1) ? "UP" : "DOWN");
        } catch (Exception ex) {
            return Map.of("status", "DOWN", "error", ex.getMessage());
        }
    }

    private Map<String, Object> checkAiService() {
        try {
            Map<String, Object> aiHealth = aiServiceClient.checkHealth();
            return Map.of("status", "UP", "details", aiHealth);
        } catch (Exception ex) {
            return Map.of("status", "DOWN", "error", ex.getMessage());
        }
    }
}
