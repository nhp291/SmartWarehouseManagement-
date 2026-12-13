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
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    @BeforeAll
    static void startStubAiServer() throws IOException {
        stubAiServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stubAiServer.createContext("/api/v1/forecast", exchange -> {
            byte[] reqBytes = exchange.getRequestBody().readAllBytes();
            JsonNode req = new ObjectMapper().readTree(reqBytes);
            int horizon = req.get("horizon_days").asInt();
            long productId = req.get("product_id").asLong();
            String sku = req.get("sku").asText();
            String json = """
                    {
                      "product_id": %d,
                      "sku": "%s",
                      "warehouse_id": null,
                      "horizon_days": %d,
                      "predicted_total_demand": 42.5,
                      "daily_average_demand": 6.07,
                      "confidence_score": 0.84,
                      "method": "moving_avg_linear_blend",
                      "daily_forecast": [{"day_index": 1, "predicted_quantity": 6.07}]
                    }
                    """.formatted(productId, sku, horizon);
            respondJson(exchange, 200, json);
        });
        stubAiServer.createContext("/api/v1/reorder-recommendations", exchange -> {
            String json = """
                    {
                      "recommendations": [
                        {
                          "product_id": 1,
                          "sku": "SKU-AI-01",
                          "product_name": "AI Test Item",
                          "warehouse_id": 1,
                          "available_quantity": 4.0,
                          "reorder_point": 20.0,
                          "days_of_supply": 2.0,
                          "recommended_order_quantity": 26.0,
                          "urgency": "HIGH",
                          "suggested_supplier_id": 1,
                          "suggested_supplier_name": "AI Supplier",
                          "rationale": "Stock below reorder point"
                        }
                      ]
                    }
                    """;
            respondJson(exchange, 200, json);
        });
        stubAiServer.createContext("/api/v1/anomalies", exchange -> {
            String json = """
                    {
                      "anomalies": [
                        {
                          "anomaly_type": "VOLUME_SPIKE",
                          "severity": "HIGH",
                          "product_id": 1,
                          "sku": "SKU-AI-01",
                          "warehouse_id": 1,
                          "metric_value": 500.0,
                          "description": "Movement outlier detected"
                        }
                      ]
                    }
                    """;
            respondJson(exchange, 200, json);
        });
        stubAiServer.createContext("/api/v1/assistant", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastAssistantRequestBody.set(body);
            JsonNode req = new ObjectMapper().readTree(body);
            String json = """
                    {
                      "answer": "Scoped response generated",
                      "used_scopes": %s,
                      "denied_scopes": %s,
                      "suggestions": ["Review reorder recommendations"]
                    }
                    """.formatted(req.get("allowed_scopes").toString(), req.get("denied_scopes").toString());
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
    void forecastReorderAnomaliesAndHistory_persistAndValidateInput() throws Exception {
        // Invalid horizon rejected cleanly with 422
        mockMvc.perform(post("/api/v1/ai/forecast")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.DemandForecastRequest(productId, warehouseId, 10))))
                .andExpect(status().isUnprocessableEntity());

        // Valid 14-day forecast succeeds and saves history
        mockMvc.perform(post("/api/v1/ai/forecast")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.DemandForecastRequest(productId, warehouseId, 14))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.horizon_days").value(14))
                .andExpect(jsonPath("$.data.predicted_total_demand").value(42.5));

        // Reorder recommendations succeed
        mockMvc.perform(post("/api/v1/ai/reorder-recommendations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.ReorderScanRequest(warehouseId, 30))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendations[0].urgency").value("HIGH"));

        // Anomalies scan succeeds
        mockMvc.perform(post("/api/v1/ai/anomalies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.AnomalyScanRequest(warehouseId, 30, 30))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.anomalies[0].anomaly_type").value("VOLUME_SPIKE"));

        // Persisted history has all 3 runs
        mockMvc.perform(get("/api/v1/ai/history")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(3));
    }

    @Test
    void aiAssistantAndEndpoints_enforceRbacPermissionsAndScopes() throws Exception {
        // INVENTORY_CLERK does not have AI_FORECAST_READ -> 403
        mockMvc.perform(post("/api/v1/ai/forecast")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.DemandForecastRequest(productId, warehouseId, 7))))
                .andExpect(status().isForbidden());

        // INVENTORY_CLERK has AI_ASSISTANT_ASK + INVENTORY_READ + REPORT_READ, but lacks PURCHASE_READ and SALES_READ
        mockMvc.perform(post("/api/v1/ai/assistant")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.AssistantQueryRequest("Show purchase orders and stock", warehouseId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.used_scopes.length()").value(2))
                .andExpect(jsonPath("$.data.denied_scopes.length()").value(2));

        JsonNode sentToPython = objectMapper.readTree(lastAssistantRequestBody.get());
        assertThat(sentToPython.get("purchase_summary").size()).isZero();
        assertThat(sentToPython.get("sales_summary").size()).isZero();
        assertThat(sentToPython.get("report_summary").size()).isGreaterThan(0);
        assertThat(sentToPython.get("inventory_summary").get("total_on_hand").asDouble()).isEqualTo(4.0);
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
