package com.iscms.backend.reporting;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.customer.dto.CreateCustomerRequest;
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

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFlywayConfig.class)
class ReportingNotificationAuditIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;
    @Autowired
    private InventoryTransactionService inventoryTransactionService;

    private String adminToken;
    private String managerToken;
    private String purchaserToken;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        adminToken = login("testadmin", "TestAdmin@123").get("accessToken").asText();

        postAsAdmin("/api/v1/users", new CreateUserRequest("mgr01", "mgr01@iscms.local", "Manager@123", "Manager", null, Set.of("MANAGER")));
        postAsAdmin("/api/v1/users", new CreateUserRequest("purch01", "purch01@iscms.local", "Purchasing@123", "Warehouse Manager", null, Set.of("WAREHOUSE_MANAGER")));

        managerToken = login("mgr01", "Manager@123").get("accessToken").asText();
        purchaserToken = login("purch01", "Purchasing@123").get("accessToken").asText();

        Long catId = postAsAdmin("/api/v1/categories", new CreateCategoryRequest("CAT-RPT", "Electronics", null));
        Long unitId = postAsAdmin("/api/v1/units", new CreateUnitRequest("PCS", "Piece", null));
        Long prodId = postAsAdmin("/api/v1/products", new CreateProductRequest(
                "SKU-RPT-01", "Smart Sensor", null, null, catId, unitId,
                new BigDecimal("100.00"), new BigDecimal("160.00"), new BigDecimal("5.000"), false
        ));
        Long supId = postAsAdmin("/api/v1/suppliers", new CreateSupplierRequest("SUP-RPT-01", "Tech Source", null, null, null, null));
        postAsAdmin("/api/v1/customers", new CreateCustomerRequest("CUST-RPT-01", "Alpha Retail", null, null, null, null));
        Long whId = postAsAdmin("/api/v1/warehouses", new CreateWarehouseRequest("WH-RPT-01", "Main WH", null, null));

        inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                prodId, whId, null, "", null, new BigDecimal("15.000"), new BigDecimal("100.00"),
                "GOODS_RECEIPT", 7001L, 70001L, "GR-RPT-01", "Initial", "testadmin"
        ));

        // Submitting PO triggers notification to MANAGER & ADMIN
        MvcResult poRes = mockMvc.perform(post("/api/v1/purchases")
                        .header("Authorization", "Bearer " + purchaserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(
                                supId, whId, LocalDate.now(), null, null,
                                List.of(new PurchaseOrderItemRequest(prodId, new BigDecimal("10.000"), new BigDecimal("100.00")))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long poId = objectMapper.readTree(poRes.getResponse().getContentAsString()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/v1/purchases/{id}/submit", poId)
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk());
    }

    @Test
    void dashboardReportsNotificationsAndAuditLogs_workWithRealDataAndRbac() throws Exception {
        // Dashboard & Reports calculate real figures
        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalProducts").value(1))
                .andExpect(jsonPath("$.data.totalWarehouses").value(1))
                .andExpect(jsonPath("$.data.totalInventoryValue").value(1500.0))
                .andExpect(jsonPath("$.data.totalPurchaseOrders").value(1));

        mockMvc.perform(get("/api/v1/reports/inventory")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].sku").value("SKU-RPT-01"));

        mockMvc.perform(get("/api/v1/reports/supplier-performance")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].totalOrders").value(1));

        mockMvc.perform(get("/api/v1/reports/export")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("type", "INVENTORY"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SKU-RPT-01")));

        // Manager received PO pending approval notification
        MvcResult notifRes = mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + managerToken)
                        .param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andReturn();

        Long notifId = objectMapper.readTree(notifRes.getResponse().getContentAsString())
                .get("data").get("items").get(0).get("id").asLong();

        mockMvc.perform(patch("/api/v1/notifications/{id}/read", notifId)
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));

        // Audit logs: ADMIN sees all modules including AUTH; MANAGER cannot filter AUTH module (403)
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("module", "AUTH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isNotEmpty());

        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + managerToken)
                        .param("module", "PURCHASE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isNotEmpty());

        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + managerToken)
                        .param("module", "AUTH"))
                .andExpect(status().isForbidden());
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
