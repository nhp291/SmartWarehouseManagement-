package com.iscms.backend.purchase;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.product.dto.CreateProductRequest;
import com.iscms.backend.masterdata.supplier.dto.CreateSupplierRequest;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
import com.iscms.backend.purchase.order.dto.CreatePurchaseOrderRequest;
import com.iscms.backend.purchase.order.dto.PurchaseOrderItemRequest;
import com.iscms.backend.purchase.receipt.dto.CreateGoodsReceiptRequest;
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
class PurchaseAndReceiptIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;

    private String adminToken;
    private String purchaserToken;
    private String managerToken;
    private String whManagerToken;
    private Long supplierId;
    private Long warehouseId;
    private Long productId;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        adminToken = login("testadmin", "TestAdmin@123").get("accessToken").asText();

        createUser("purch01", "Purchasing@123", Set.of("WAREHOUSE_MANAGER"));
        createUser("mgr01", "Manager@123", Set.of("MANAGER"));
        createUser("whmgr01", "WhManager@123", Set.of("WAREHOUSE_MANAGER"));

        purchaserToken = login("purch01", "Purchasing@123").get("accessToken").asText();
        managerToken = login("mgr01", "Manager@123").get("accessToken").asText();
        whManagerToken = login("whmgr01", "WhManager@123").get("accessToken").asText();

        Long catId = postAsAdmin("/api/v1/categories", new CreateCategoryRequest("CAT-PO", "Electronics", null));
        Long unitId = postAsAdmin("/api/v1/units", new CreateUnitRequest("PCS", "Piece", null));
        productId = postAsAdmin("/api/v1/products", new CreateProductRequest(
                "SKU-PO-01", "Router Pro", null, null, catId, unitId,
                new BigDecimal("100.00"), new BigDecimal("150.00"), new BigDecimal("5.000"), false
        ));
        supplierId = postAsAdmin("/api/v1/suppliers", new CreateSupplierRequest(
                "SUP-PO-01", "NetSupply", null, null, null, null
        ));
        warehouseId = postAsAdmin("/api/v1/warehouses", new CreateWarehouseRequest("WH-PO-01", "North WH", null, null));
    }

    @Test
    void purchaseApprovalMakerCheckerAndPartialReceipts_workCorrectly() throws Exception {
        // Create PO with 10 units
        MvcResult poRes = mockMvc.perform(post("/api/v1/purchases")
                        .header("Authorization", "Bearer " + purchaserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(
                                supplierId, warehouseId, LocalDate.now(), LocalDate.now().plusDays(7),
                                "Urgent restock",
                                List.of(new PurchaseOrderItemRequest(productId, new BigDecimal("10.000"), new BigDecimal("100.00")))
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();

        JsonNode poData = objectMapper.readTree(poRes.getResponse().getContentAsString()).get("data");
        Long poId = poData.get("id").asLong();
        Long poItemId = poData.get("items").get(0).get("id").asLong();

        // Receipt before approval -> 422
        mockMvc.perform(post("/api/v1/receipts")
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGoodsReceiptRequest(
                                poId, null, List.of(new CreateGoodsReceiptRequest.GoodsReceiptItemRequest(
                                        poItemId, null, null, null, new BigDecimal("5.000"), null, null, null
                                ))
                        ))))
                .andExpect(status().isUnprocessableEntity());

        // Submit PO
        mockMvc.perform(post("/api/v1/purchases/{id}/submit", poId)
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        // Creator (even if using admin who didn't create? Here test if creator has PURCHASE_APPROVE - test maker-checker with admin creating & trying to self-approve)
        MvcResult adminPoRes = mockMvc.perform(post("/api/v1/purchases")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(
                                supplierId, warehouseId, LocalDate.now(), null, null,
                                List.of(new PurchaseOrderItemRequest(productId, new BigDecimal("2.000"), new BigDecimal("100.00")))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long adminPoId = objectMapper.readTree(adminPoRes.getResponse().getContentAsString()).get("data").get("id").asLong();
        mockMvc.perform(post("/api/v1/purchases/{id}/submit", adminPoId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/purchases/{id}/approve", adminPoId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_BUSINESS_RULE"));

        // Manager approves purch01's PO
        mockMvc.perform(post("/api/v1/purchases/{id}/approve", poId)
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // Over-receiving 11 out of 10 -> 422
        mockMvc.perform(post("/api/v1/receipts")
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGoodsReceiptRequest(
                                poId, null, List.of(new CreateGoodsReceiptRequest.GoodsReceiptItemRequest(
                                        poItemId, null, null, null, new BigDecimal("11.000"), null, null, null
                                ))
                        ))))
                .andExpect(status().isUnprocessableEntity());

        // Partial receipt 1: 6 units
        MvcResult gr1Res = mockMvc.perform(post("/api/v1/receipts")
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGoodsReceiptRequest(
                                poId, "Batch 1", List.of(new CreateGoodsReceiptRequest.GoodsReceiptItemRequest(
                                        poItemId, null, "LOT-1", null, new BigDecimal("6.000"), BigDecimal.ZERO, BigDecimal.ZERO, "Good"
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long gr1Id = objectMapper.readTree(gr1Res.getResponse().getContentAsString()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/v1/receipts/{id}/confirm", gr1Id)
                        .header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        // Confirming same receipt twice -> 409
        mockMvc.perform(post("/api/v1/receipts/{id}/confirm", gr1Id)
                        .header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isConflict());

        // PO is now PARTIALLY_RECEIVED
        mockMvc.perform(get("/api/v1/purchases/{id}", poId)
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PARTIALLY_RECEIVED"));

        // Partial receipt 2: remaining 4 units -> PO becomes RECEIVED
        MvcResult gr2Res = mockMvc.perform(post("/api/v1/receipts")
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGoodsReceiptRequest(
                                poId, "Batch 2", List.of(new CreateGoodsReceiptRequest.GoodsReceiptItemRequest(
                                        poItemId, null, "LOT-2", null, new BigDecimal("4.000"), BigDecimal.ZERO, BigDecimal.ZERO, "Good"
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long gr2Id = objectMapper.readTree(gr2Res.getResponse().getContentAsString()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/v1/receipts/{id}/confirm", gr2Id)
                        .header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/purchases/{id}", poId)
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RECEIVED"));

        // Check supplier history & inventory
        mockMvc.perform(get("/api/v1/suppliers/{id}/purchase-orders", supplierId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2));

        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(warehouseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onHand").value(10.0));
    }

    private void createUser(String username, String password, Set<String> roles) throws Exception {
        postAsAdmin("/api/v1/users", new CreateUserRequest(
                username, username + "@iscms.local", password, username, null, roles
        ));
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
