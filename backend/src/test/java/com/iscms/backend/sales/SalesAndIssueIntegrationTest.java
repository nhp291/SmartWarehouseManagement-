package com.iscms.backend.sales;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.customer.dto.CreateCustomerRequest;
import com.iscms.backend.masterdata.product.dto.CreateProductRequest;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
import com.iscms.backend.sales.issue.dto.CreateGoodsIssueRequest;
import com.iscms.backend.sales.order.dto.CreateSalesOrderRequest;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.support.TestDatabaseCleaner;
import com.iscms.backend.support.TestFlywayConfig;
import com.iscms.backend.warehouse.dto.CreateWarehouseRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFlywayConfig.class)
class SalesAndIssueIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;
    @Autowired
    private InventoryTransactionService inventoryTransactionService;

    private String adminToken;
    private String salesToken;
    private String managerToken;
    private String whManagerToken;
    private Long customerId;
    private Long warehouseId;
    private Long productId;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        adminToken = login("testadmin", "TestAdmin@123").get("accessToken").asText();

        postAsAdmin("/api/v1/users", new CreateUserRequest("sales01", "sales01@iscms.local", "Sales@123", "Sales", null, Set.of("SALES_STAFF")));
        postAsAdmin("/api/v1/users", new CreateUserRequest("mgr01", "mgr01@iscms.local", "Manager@123", "Manager", null, Set.of("MANAGER")));
        postAsAdmin("/api/v1/users", new CreateUserRequest("whmgr01", "whmgr01@iscms.local", "WhManager@123", "WH Manager", null, Set.of("WAREHOUSE_MANAGER")));

        salesToken = login("sales01", "Sales@123").get("accessToken").asText();
        managerToken = login("mgr01", "Manager@123").get("accessToken").asText();
        whManagerToken = login("whmgr01", "WhManager@123").get("accessToken").asText();

        Long catId = postAsAdmin("/api/v1/categories", new CreateCategoryRequest("CAT-SO", "Devices", null));
        Long unitId = postAsAdmin("/api/v1/units", new CreateUnitRequest("PCS", "Piece", null));
        productId = postAsAdmin("/api/v1/products", new CreateProductRequest(
                "SKU-SO-01", "POS Terminal", null, null, catId, unitId,
                new BigDecimal("200.00"), new BigDecimal("350.00"), new BigDecimal("2.000"), false
        ));
        customerId = postAsAdmin("/api/v1/customers", new CreateCustomerRequest("CUST-SO-01", "City Mart", null, null, null, null));
        warehouseId = postAsAdmin("/api/v1/warehouses", new CreateWarehouseRequest("WH-SO-01", "South WH", null, null));

        // Seed 10 units in inventory
        inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                productId, warehouseId, null, "", null, new BigDecimal("10.000"), new BigDecimal("200.00"),
                "GOODS_RECEIPT", 9001L, 90001L, "GR-SEED", "Seed stock", "testadmin"
        ));
    }

    @Test
    void salesReservationGoodsIssueAndDoubleConfirmPrevention_workCorrectly() throws Exception {
        // SO-1 for 7 units
        MvcResult so1Res = mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSalesOrderRequest(
                                customerId, warehouseId, LocalDate.now(), LocalDate.now().plusDays(3), null,
                                List.of(new CreateSalesOrderRequest.SalesOrderItemRequest(productId, new BigDecimal("7.000"), null))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode so1Data = objectMapper.readTree(so1Res.getResponse().getContentAsString()).get("data");
        Long so1Id = so1Data.get("id").asLong();
        Long so1ItemId = so1Data.get("items").get(0).get("id").asLong();

        // SO-2 draft for 5 units (created before SO-1 approves)
        MvcResult so2Res = mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSalesOrderRequest(
                                customerId, warehouseId, LocalDate.now(), LocalDate.now().plusDays(3), null,
                                List.of(new CreateSalesOrderRequest.SalesOrderItemRequest(productId, new BigDecimal("5.000"), null))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long so2Id = objectMapper.readTree(so2Res.getResponse().getContentAsString()).get("data").get("id").asLong();

        // Submit & approve SO-1 -> reserves 7 units (available drops to 3)
        mockMvc.perform(post("/api/v1/sales/{id}/submit", so1Id).header("Authorization", "Bearer " + salesToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/sales/{id}/approve", so1Id).header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // SO-2 submits for 5 units -> fails because only 3 available!
        mockMvc.perform(post("/api/v1/sales/{id}/submit", so2Id).header("Authorization", "Bearer " + salesToken))
                .andExpect(status().isUnprocessableEntity());

        // Issue 7 units for SO-1
        MvcResult giRes = mockMvc.perform(post("/api/v1/issues")
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGoodsIssueRequest(
                                so1Id, "Full dispatch",
                                List.of(new CreateGoodsIssueRequest.GoodsIssueItemRequest(
                                        so1ItemId, null, null, new BigDecimal("7.000")
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long giId = objectMapper.readTree(giRes.getResponse().getContentAsString()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/v1/issues/{id}/confirm", giId)
                        .header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.deliveryStatus").value("DISPATCHED"));

        // Confirming same goods issue twice -> 409
        mockMvc.perform(post("/api/v1/issues/{id}/confirm", giId)
                        .header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isConflict());

        // Check stock: onHand = 3, reserved = 0, available = 3
        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(warehouseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onHand").value(3.0))
                .andExpect(jsonPath("$.data.reserved").value(0.0))
                .andExpect(jsonPath("$.data.available").value(3.0));

        // SO-1 is SHIPPED and customer history shows 2 orders
        mockMvc.perform(get("/api/v1/sales/{id}", so1Id).header("Authorization", "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SHIPPED"));

        mockMvc.perform(get("/api/v1/customers/{id}/sales-orders", customerId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    private Long postAsAdmin(String uri, Object payload) throws Exception {
        MvcResult result = mockMvc.perform(post(uri)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("data").get("id").asLong();
    }

    private JsonNode login(String identifier, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(identifier, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
    }
}
