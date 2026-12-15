package com.iscms.backend.integration.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.integration.ai.dto.AiDtos;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.product.dto.CreateProductRequest;
import com.iscms.backend.masterdata.supplier.dto.CreateSupplierRequest;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
import com.iscms.backend.purchase.order.dto.CreatePurchaseOrderRequest;
import com.iscms.backend.purchase.order.dto.PurchaseOrderItemRequest;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.support.TestDatabaseCleaner;
import com.iscms.backend.support.TestFlywayConfig;
import com.iscms.backend.warehouse.dto.CreateWarehouseRequest;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFlywayConfig.class)
class AiIntegrationTest {

    private static HttpServer stubAiServer;
    private static final AtomicReference<String> lastAssistantRequestBody = new AtomicReference<>();
    private static final AtomicReference<String> lastInternalApiKey = new AtomicReference<>();
    private static volatile long activeProductId = 1L;
    private static volatile long activeWarehouseId = 1L;

    @BeforeAll
    static void startStubAiServer() throws IOException {
        stubAiServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stubAiServer.createContext("/internal/v1/forecast", exchange -> {
            lastInternalApiKey.set(exchange.getRequestHeaders().getFirst("X-Internal-API-Key"));
            byte[] reqBytes = exchange.getRequestBody().readAllBytes();
            JsonNode req = new ObjectMapper().readTree(reqBytes);
            int horizon = req.get("horizon_days").asInt();
            long productId = req.get("product_id").asLong();
            String sku = req.get("sku").asText();
            String json = """
                    {
                      "product_id": %d,
                      "sku": "%s",
                      "product_name": "AI Test Item",
                      "warehouse_id": null,
                      "horizon_days": %d,
                      "predicted_total_demand": 42.5,
                      "daily_average_demand": 6.07,
                      "confidence_score": 0.84,
                      "method": "weighted_moving_average",
                      "data_quality": "GOOD",
                      "warning": null,
                      "generated_at": "%s",
                      "evaluation_metrics": {
                        "holdout_days": 5,
                        "mae": 1.2,
                        "rmse": 1.5,
                        "wape": 0.14,
                        "mape": 0.15,
                        "baseline_model": "moving_average_baseline",
                        "baseline_mae": 1.8,
                        "baseline_rmse": 2.1,
                        "candidates_evaluated": ["moving_average_baseline", "weighted_moving_average"]
                      },
                      "history_series": [{"date": "2026-12-01", "outbound_quantity": 5.0}],
                      "daily_forecast": [{"day_index": 1, "forecast_date": "2026-12-02", "predicted_quantity": 6.07, "lower_bound": 4.0, "upper_bound": 8.0}]
                    }
                    """.formatted(productId, sku, horizon, Instant.now().toString());
            respondJson(exchange, 200, json);
        });
        stubAiServer.createContext("/internal/v1/reorder", exchange -> {
            lastInternalApiKey.set(exchange.getRequestHeaders().getFirst("X-Internal-API-Key"));
            String json = """
                    {
                      "recommendations": [
                        {
                          "product_id": %d,
                          "sku": "SKU-AI-01",
                          "product_name": "AI Test Item",
                          "warehouse_id": %d,
                          "warehouse_name": "AI Warehouse",
                          "unit_code": "PCS",
                          "current_stock": 4.0,
                          "reserved_stock": 0.0,
                          "available_quantity": 4.0,
                          "incoming_quantity": 0.0,
                          "min_stock_level": 10.0,
                          "safety_stock": 10.0,
                          "forecast_demand": 15.0,
                          "reorder_point": 20.0,
                          "days_of_supply": 2.0,
                          "recommended_order_quantity": 26.0,
                          "urgency": "HIGH",
                          "suggested_supplier_id": 1,
                          "suggested_supplier_name": "AI Supplier",
                          "lead_time_days": 5,
                          "rationale": "Stock below reorder point",
                          "generated_at": "%s"
                        }
                      ],
                      "skipped_covered_by_incoming": 0,
                      "generated_at": "%s"
                    }
                    """.formatted(activeProductId, activeWarehouseId, Instant.now().toString(), Instant.now().toString());
            respondJson(exchange, 200, json);
        });
        stubAiServer.createContext("/internal/v1/anomaly-detection", exchange -> {
            lastInternalApiKey.set(exchange.getRequestHeaders().getFirst("X-Internal-API-Key"));
            String json = """
                    {
                      "anomalies": [
                        {
                          "anomaly_type": "LOW_STOCK",
                          "severity": "HIGH",
                          "product_id": %d,
                          "sku": "SKU-AI-01",
                          "product_name": "AI Test Item",
                          "warehouse_id": %d,
                          "warehouse_name": "AI Warehouse",
                          "metric_value": 4.0,
                          "expected_value": 10.0,
                          "description": "Available quantity below minimum threshold",
                          "recommendation": "Create purchase order soon",
                          "detected_at": "%s"
                        }
                      ],
                      "detected_at": "%s"
                    }
                    """.formatted(activeProductId, activeWarehouseId, Instant.now().toString(), Instant.now().toString());
            respondJson(exchange, 200, json);
        });
        stubAiServer.createContext("/internal/v1/chat", exchange -> {
            lastInternalApiKey.set(exchange.getRequestHeaders().getFirst("X-Internal-API-Key"));
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastAssistantRequestBody.set(body);
            JsonNode req = new ObjectMapper().readTree(body);
            String json = """
                    {
                      "answer": "Dữ liệu tồn kho trong phạm vi quyền: tổng tồn 4.",
                      "intent": "INVENTORY",
                      "used_scopes": %s,
                      "denied_scopes": %s,
                      "suggestions": ["Xem gợi ý nhập hàng"],
                      "data_tables": [],
                      "llm_used": false,
                      "llm_provider": "deterministic-fallback",
                      "generated_at": "%s"
                    }
                    """.formatted(req.get("allowed_scopes").toString(), req.get("denied_scopes").toString(), Instant.now().toString());
            respondJson(exchange, 200, json);
        });
        stubAiServer.start();
    }

    @AfterAll
    static void stopStubAiServer() {
        if (stubAiServer != null) {
            stubAiServer.stop(0);
        }
    }

    @DynamicPropertySource
    static void overrideAiBaseUrl(DynamicPropertyRegistry registry) {
        registry.add("app.ai-service.base-url", () -> "http://127.0.0.1:" + stubAiServer.getAddress().getPort());
    }

    private static void respondJson(com.sun.net.httpserver.HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;
    @Autowired
    private InventoryTransactionService inventoryTransactionService;

    private String adminToken;
    private String clerkToken;
    private Long productId;
    private Long warehouseId;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        adminToken = login("testadmin", "TestAdmin@123");

        postAsAdmin("/api/v1/users", new CreateUserRequest(
                "clerk_ai", "clerk_ai@iscms.local", "ClerkPass@123", "Clerk AI", null, Set.of("INVENTORY_CLERK")));
        clerkToken = login("clerk_ai", "ClerkPass@123");

        Long catId = postAsAdmin("/api/v1/categories", new CreateCategoryRequest("CAT-AI", "AI Category", null));
        Long unitId = postAsAdmin("/api/v1/units", new CreateUnitRequest("PCS", "Piece", null));
        productId = postAsAdmin("/api/v1/products", new CreateProductRequest(
                "SKU-AI-01", "AI Test Item", null, null, catId, unitId,
                new BigDecimal("25.00"), new BigDecimal("50.00"), new BigDecimal("10.000"), false
        ));
        Long supplierId = postAsAdmin("/api/v1/suppliers", new CreateSupplierRequest("SUP-AI", "AI Supplier", null, null, null, null));
        warehouseId = postAsAdmin("/api/v1/warehouses", new CreateWarehouseRequest("WH-AI", "AI Warehouse", null, null));
        activeProductId = productId;
        activeWarehouseId = warehouseId;

        inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                productId, warehouseId, null, "", null, new BigDecimal("20.000"), new BigDecimal("25.00"),
                "GOODS_RECEIPT", 9101L, 91001L, "GR-AI-01", "Seed", "testadmin"
        ));
        inventoryTransactionService.recordOutbound(new InventoryTransactionService.OutboundCommand(
                productId, warehouseId, null, "", new BigDecimal("16.000"), false,
                "GOODS_ISSUE", 9102L, 91002L, "GI-AI-01", "Outbound demand", "testadmin"
        ));

        mockMvc.perform(post("/api/v1/purchases")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(
                                supplierId, warehouseId, LocalDate.now(), null, null,
                                List.of(new PurchaseOrderItemRequest(productId, new BigDecimal("10.000"), new BigDecimal("25.00")))
                        ))))
                .andExpect(status().isCreated());
    }

    @Test
    void forecastReorderAnomaliesAlertsOverviewAndHistory_workEndToEnd() throws Exception {
        // Unauthenticated call -> 401
        mockMvc.perform(get("/api/v1/ai/overview"))
                .andExpect(status().isUnauthorized());

        // Invalid horizon rejected cleanly with 422
        mockMvc.perform(post("/api/v1/ai/forecast/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.DemandForecastRequest(productId, warehouseId, 10))))
                .andExpect(status().isUnprocessableEntity());

        // Valid 14-day forecast succeeds, forwards internal API key, and saves history
        mockMvc.perform(post("/api/v1/ai/forecast/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.DemandForecastRequest(productId, warehouseId, 14))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.horizon_days").value(14))
                .andExpect(jsonPath("$.data.predicted_total_demand").value(42.5))
                .andExpect(jsonPath("$.data.evaluation_metrics.mae").value(1.2));
        assertThat(lastInternalApiKey.get()).isEqualTo("test-internal-ai-key");

        // Reorder recommendations succeed
        mockMvc.perform(post("/api/v1/ai/reorder-recommendations/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.ReorderScanRequest(warehouseId, 30))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendations[0].urgency").value("HIGH"));

        // Anomalies scan succeeds and persists alert into ai_inventory_alerts
        mockMvc.perform(post("/api/v1/ai/inventory-alerts/detect")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.AnomalyScanRequest(warehouseId, 30, 30))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.anomalies[0].anomaly_type").value("LOW_STOCK"));

        // Query persisted alerts & overview
        MvcResult alertsRes = mockMvc.perform(get("/api/v1/ai/inventory-alerts")
                        .param("status", "OPEN")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andReturn();
        long alertId = objectMapper.readTree(alertsRes.getResponse().getContentAsString())
                .get("data").get("items").get(0).get("id").asLong();

        mockMvc.perform(get("/api/v1/ai/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.openAlertsTotal").value(1))
                .andExpect(jsonPath("$.data.latestReorderCount").value(1));

        // Clerk lacks AI_ALERT_MANAGE -> 403
        mockMvc.perform(patch("/api/v1/ai/inventory-alerts/" + alertId + "/status")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.UpdateAlertStatusRequest("ACKNOWLEDGED"))))
                .andExpect(status().isForbidden());

        // Admin can acknowledge alert -> 200
        mockMvc.perform(patch("/api/v1/ai/inventory-alerts/" + alertId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.UpdateAlertStatusRequest("ACKNOWLEDGED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACKNOWLEDGED"));

        // Persisted history has all 3 runs
        mockMvc.perform(get("/api/v1/ai/history")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(3));
    }

    @Test
    void aiAssistantAndConversations_enforceRbacPermissionsScopesAndOwnership() throws Exception {
        // INVENTORY_CLERK does not have AI_FORECAST_READ -> 403
        mockMvc.perform(post("/api/v1/ai/forecast")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.DemandForecastRequest(productId, warehouseId, 7))))
                .andExpect(status().isForbidden());

        // INVENTORY_CLERK chats -> persists conversation & respects denied PURCHASE/SALES scopes
        MvcResult chatRes = mockMvc.perform(post("/api/v1/ai/chat")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.AssistantQueryRequest("Show purchase orders and stock", warehouseId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.used_scopes.length()").value(2))
                .andExpect(jsonPath("$.data.denied_scopes.length()").value(2))
                .andReturn();
        long conversationId = objectMapper.readTree(chatRes.getResponse().getContentAsString())
                .get("data").get("conversation_id").asLong();

        JsonNode sentToPython = objectMapper.readTree(lastAssistantRequestBody.get());
        assertThat(sentToPython.get("purchase_summary").size()).isZero();
        assertThat(sentToPython.get("sales_summary").size()).isZero();
        assertThat(sentToPython.get("report_summary").size()).isGreaterThan(0);
        assertThat(sentToPython.get("inventory_summary").get("total_on_hand").asDouble()).isEqualTo(4.0);

        // Clerk can list and read own conversation messages (2 turns: USER + ASSISTANT)
        mockMvc.perform(get("/api/v1/ai/conversations")
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        mockMvc.perform(get("/api/v1/ai/conversations/" + conversationId + "/messages")
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // Another user (admin) cannot read or delete Clerk's private conversation -> 403
        mockMvc.perform(get("/api/v1/ai/conversations/" + conversationId + "/messages")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/ai/conversations/" + conversationId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // Owner can delete own conversation -> 200
        mockMvc.perform(delete("/api/v1/ai/conversations/" + conversationId)
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk());
    }

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(username, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("accessToken").asText();
    }

    private Long postAsAdmin(String url, Object body) throws Exception {
        MvcResult res = mockMvc.perform(post(url)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();
    }
}
