package com.iscms.backend.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.integration.ai.entity.AiRecommendation;
import com.iscms.backend.integration.ai.repository.AiRecommendationRepository;
import com.iscms.backend.inventory.adjustment.dto.CreateAdjustmentRequest;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.customer.dto.CreateCustomerRequest;
import com.iscms.backend.masterdata.product.dto.CreateProductRequest;
import com.iscms.backend.masterdata.supplier.dto.CreateSupplierRequest;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
import com.iscms.backend.purchase.order.dto.CreatePurchaseOrderRequest;
import com.iscms.backend.purchase.order.dto.PurchaseOrderItemRequest;
import com.iscms.backend.purchase.receipt.dto.CreateGoodsReceiptRequest;
import com.iscms.backend.sales.issue.dto.CreateGoodsIssueRequest;
import com.iscms.backend.sales.order.dto.CreateSalesOrderRequest;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.rbac.dto.CreateRoleRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.support.TestDatabaseCleaner;
import com.iscms.backend.support.TestFlywayConfig;
import com.iscms.backend.warehouse.dto.AssignWarehouseUsersRequest;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFlywayConfig.class)
class WorkflowValidationAndConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;
    @Autowired
    private InventoryTransactionService inventoryTransactionService;
    @Autowired
    private AiRecommendationRepository aiRecommendationRepository;

    private String adminToken;
    private String managerToken;
    private String salesToken;
    private String purchaserToken;
    private Long wh1Id;
    private Long wh2Id;
    private Long prodId;
    private Long supId;
    private Long custId;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        adminToken = login("testadmin", "TestAdmin@123");

        postAsAdmin("/api/v1/users", new CreateUserRequest("mgr_q", "mgr_q@iscms.local", "Manager@123", "Mgr", null, Set.of("MANAGER")));
        postAsAdmin("/api/v1/users", new CreateUserRequest("sales_q", "sales_q@iscms.local", "Sales@1234", "Sales", null, Set.of("SALES_STAFF")));
        postAsAdmin("/api/v1/users", new CreateUserRequest("purch_q", "purch_q@iscms.local", "Purch@1234", "Warehouse Mgr", null, Set.of("WAREHOUSE_MANAGER")));

        managerToken = login("mgr_q", "Manager@123");
        salesToken = login("sales_q", "Sales@1234");
        purchaserToken = login("purch_q", "Purch@1234");

        Long catId = postAsAdmin("/api/v1/categories", new CreateCategoryRequest("CAT-QA", "QA Cat", null));
        Long unitId = postAsAdmin("/api/v1/units", new CreateUnitRequest("PCS", "Piece", null));
        prodId = postAsAdmin("/api/v1/products", new CreateProductRequest(
                "SKU-QA-01", "QA Widget", null, null, catId, unitId,
                new BigDecimal("20.00"), new BigDecimal("40.00"), new BigDecimal("2.000"), false
        ));
        supId = postAsAdmin("/api/v1/suppliers", new CreateSupplierRequest("SUP-QA", "QA Supplier", null, null, null, null));
        custId = postAsAdmin("/api/v1/customers", new CreateCustomerRequest("CUST-QA", "QA Customer", null, null, null, null));
        wh1Id = postAsAdmin("/api/v1/warehouses", new CreateWarehouseRequest("WH-QA-1", "WH One", null, null));
        wh2Id = postAsAdmin("/api/v1/warehouses", new CreateWarehouseRequest("WH-QA-2", "WH Two", null, null));

        inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                prodId, wh1Id, null, "", null, new BigDecimal("10.000"), new BigDecimal("20.00"),
                "GOODS_RECEIPT", 8001L, 80001L, "GR-QA-INIT", "Init", "testadmin"
        ));
    }

    @Test
    void concurrentSalesOrderApproval_preventsOversellingReservation() throws Exception {
        // Two Sales Orders each requesting 8 units when only 10 units are available
        Long so1 = createAndSubmitSo(new BigDecimal("8.000"));
        Long so2 = createAndSubmitSo(new BigDecimal("8.000"));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (Long soId : List.of(so1, so2)) {
            futures.add(pool.submit(() -> {
                gate.await();
                return mockMvc.perform(post("/api/v1/sales/{id}/approve", soId)
                                .header("Authorization", "Bearer " + managerToken))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }
        gate.countDown();

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : futures) {
            statuses.add(f.get());
        }
        pool.shutdown();

        // One approval succeeds (200), the competing one fails due to insufficient available stock (422 or 409)
        assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s == 422 || s == 409).count()).isEqualTo(1);

        // Reserved stock is exactly 8, available is 2 (never negative)
        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(prodId))
                        .param("warehouseId", String.valueOf(wh1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reserved").value(8.0))
                .andExpect(jsonPath("$.data.available").value(2.0));
    }

    @Test
    void warehouseScope_blocksCrossWarehouseApproveRejectAndAiHistory() throws Exception {
        // Create custom scoped approver role assigned ONLY to wh1
        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateRoleRequest(
                                "WH_SUPERVISOR", "WH Supervisor", "Scoped approver",
                                Set.of("PURCHASE_READ", "PURCHASE_APPROVE", "SALES_READ", "SALES_APPROVE", "AI_FORECAST_READ")
                        ))))
                .andExpect(status().isCreated());

        Long supUserId = postAsAdmin("/api/v1/users", new CreateUserRequest(
                "whsup", "whsup@iscms.local", "SupPass@123", "WH Sup", null, Set.of("WH_SUPERVISOR")));

        mockMvc.perform(put("/api/v1/warehouses/{id}/users", wh1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignWarehouseUsersRequest(Set.of(supUserId)))))
                .andExpect(status().isOk());

        String supToken = login("whsup", "SupPass@123");

        // Create and submit a PO in WH2
        MvcResult poRes = mockMvc.perform(post("/api/v1/purchases")
                        .header("Authorization", "Bearer " + purchaserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(
                                supId, wh2Id, LocalDate.now(), null, null,
                                List.of(new PurchaseOrderItemRequest(prodId, new BigDecimal("5.000"), new BigDecimal("20.00")))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long wh2PoId = objectMapper.readTree(poRes.getResponse().getContentAsString()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/v1/purchases/{id}/submit", wh2PoId)
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk());

        // Scoped supervisor cannot approve or reject WH2 PO -> 403
        mockMvc.perform(post("/api/v1/purchases/{id}/approve", wh2PoId)
                        .header("Authorization", "Bearer " + supToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/purchases/{id}/reject", wh2PoId)
                        .header("Authorization", "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Test\"}"))
                .andExpect(status().isForbidden());

        // AI history returns only WH1 entries for scoped user
        saveAiHistory(wh1Id);
        saveAiHistory(wh2Id);
        mockMvc.perform(get("/api/v1/ai/history")
                        .header("Authorization", "Bearer " + supToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].warehouseId").value(wh1Id));
    }

    @Test
    void validationExceptionHandlersAndDuplicateLineGuards_workCorrectly() throws Exception {
        // Missing required query param -> 400 ERR_INVALID_REQUEST
        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_INVALID_REQUEST"));

        // Unsupported HTTP method -> 405 ERR_METHOD_NOT_ALLOWED
        mockMvc.perform(delete("/api/v1/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("ERR_METHOD_NOT_ALLOWED"));

        // Negative unitCost in StockAdjustment -> 400 ERR_VALIDATION
        mockMvc.perform(post("/api/v1/adjustments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAdjustmentRequest(
                                wh1Id, null, "Audit fix", null,
                                List.of(new CreateAdjustmentRequest.AdjustmentItemInput(
                                        prodId, null, null, new BigDecimal("2.000"), new BigDecimal("-5.00"), "neg cost"
                                ))
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));

        // Cancelled GoodsReceipt should NOT block cancelling approved PO; duplicate poItemId over-receive blocked
        MvcResult poRes = mockMvc.perform(post("/api/v1/purchases")
                        .header("Authorization", "Bearer " + purchaserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(
                                supId, wh1Id, LocalDate.now(), null, null,
                                List.of(new PurchaseOrderItemRequest(prodId, new BigDecimal("5.000"), new BigDecimal("20.00")))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        var poNode = objectMapper.readTree(poRes.getResponse().getContentAsString()).get("data");
        Long poId = poNode.get("id").asLong();
        Long poItemId = poNode.get("items").get(0).get("id").asLong();

        mockMvc.perform(post("/api/v1/purchases/{id}/submit", poId).header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/purchases/{id}/approve", poId).header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        // Duplicate poItemId summing to 6 > 5 rejected -> 422
        mockMvc.perform(post("/api/v1/receipts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGoodsReceiptRequest(
                                poId, "Dup lines",
                                List.of(
                                        new CreateGoodsReceiptRequest.GoodsReceiptItemRequest(poItemId, null, null, null, new BigDecimal("3.000"), null, null, null),
                                        new CreateGoodsReceiptRequest.GoodsReceiptItemRequest(poItemId, null, null, null, new BigDecimal("3.000"), null, null, null)
                                )
                        ))))
                .andExpect(status().isUnprocessableEntity());

        // Valid draft receipt then cancelled -> PO can now be cancelled
        MvcResult grRes = mockMvc.perform(post("/api/v1/receipts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGoodsReceiptRequest(
                                poId, "Draft GR",
                                List.of(new CreateGoodsReceiptRequest.GoodsReceiptItemRequest(poItemId, null, null, null, new BigDecimal("2.000"), null, null, null))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long grId = objectMapper.readTree(grRes.getResponse().getContentAsString()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/v1/receipts/{id}/cancel", grId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/purchases/{id}/cancel", poId).header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    private Long createAndSubmitSo(BigDecimal qty) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSalesOrderRequest(
                                custId, wh1Id, LocalDate.now(), null, null,
                                List.of(new CreateSalesOrderRequest.SalesOrderItemRequest(prodId, qty, new BigDecimal("40.00")))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long soId = objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();
        mockMvc.perform(post("/api/v1/sales/{id}/submit", soId).header("Authorization", "Bearer " + salesToken))
                .andExpect(status().isOk());
        return soId;
    }

    private void saveAiHistory(Long whId) {
        AiRecommendation rec = new AiRecommendation();
        rec.setRecommendationType("FORECAST");
        rec.setProductId(prodId);
        rec.setWarehouseId(whId);
        rec.setHorizonDays(7);
        rec.setPayloadJson("{}");
        rec.setRequestedBy("testadmin");
        rec.setCreatedAt(Instant.now());
        aiRecommendationRepository.save(rec);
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
