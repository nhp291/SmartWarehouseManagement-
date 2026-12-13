package com.iscms.backend.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.inventory.stocktake.dto.CreateStocktakeRequest;
import com.iscms.backend.inventory.stocktake.dto.RecordStocktakeCountsRequest;
import com.iscms.backend.inventory.transfer.dto.CreateStockTransferRequest;
import com.iscms.backend.inventory.transfer.dto.ReceiveStockTransferRequest;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.product.dto.CreateProductRequest;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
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
class PhaseGStocktakeAdjustmentTransferIntegrationTest {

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
    private String managerToken;
    private String whManagerToken;
    private Long productId;
    private Long wh1Id;
    private Long wh2Id;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        adminToken = login("testadmin", "TestAdmin@123").get("accessToken").asText();

        postAsAdmin("/api/v1/users", new CreateUserRequest("clerk01", "clerk01@iscms.local", "Clerk@123", "Clerk", null, Set.of("INVENTORY_CLERK")));
        postAsAdmin("/api/v1/users", new CreateUserRequest("mgr01", "mgr01@iscms.local", "Manager@123", "Manager", null, Set.of("MANAGER")));
        postAsAdmin("/api/v1/users", new CreateUserRequest("whmgr01", "whmgr01@iscms.local", "WhManager@123", "WH Manager", null, Set.of("WAREHOUSE_MANAGER")));

        clerkToken = login("clerk01", "Clerk@123").get("accessToken").asText();
        managerToken = login("mgr01", "Manager@123").get("accessToken").asText();
        whManagerToken = login("whmgr01", "WhManager@123").get("accessToken").asText();

        Long catId = postAsAdmin("/api/v1/categories", new CreateCategoryRequest("CAT-G", "Peripherals", null));
        Long unitId = postAsAdmin("/api/v1/units", new CreateUnitRequest("PCS", "Piece", null));
        productId = postAsAdmin("/api/v1/products", new CreateProductRequest(
                "SKU-G-01", "Label Printer", null, null, catId, unitId,
                new BigDecimal("50.00"), new BigDecimal("80.00"), new BigDecimal("2.000"), false
        ));
        wh1Id = postAsAdmin("/api/v1/warehouses", new CreateWarehouseRequest("WH-G-01", "Source WH", null, null));
        wh2Id = postAsAdmin("/api/v1/warehouses", new CreateWarehouseRequest("WH-G-02", "Dest WH", null, null));

        inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                productId, wh1Id, null, "", null, new BigDecimal("20.000"), new BigDecimal("50.00"),
                "GOODS_RECEIPT", 8001L, 80001L, "GR-G-SEED", "Seed", "testadmin"
        ));
    }

    @Test
    void stocktakeAndAdjustmentApprovalWorkflow_workCorrectly() throws Exception {
        MvcResult stRes = mockMvc.perform(post("/api/v1/stocktakes")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateStocktakeRequest(
                                wh1Id, "Monthly cycle count",
                                List.of(new CreateStocktakeRequest.StocktakeItemInput(productId, null))
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.items[0].systemQuantity").value(20.0))
                .andReturn();
        JsonNode stData = objectMapper.readTree(stRes.getResponse().getContentAsString()).get("data");
        Long stId = stData.get("id").asLong();
        Long stItemId = stData.get("items").get(0).get("id").asLong();

        mockMvc.perform(post("/api/v1/stocktakes/{id}/start", stId).header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk());

        // Count 18 units (variance = -2)
        mockMvc.perform(post("/api/v1/stocktakes/{id}/counts", stId)
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RecordStocktakeCountsRequest(
                                List.of(new RecordStocktakeCountsRequest.CountEntry(stItemId, new BigDecimal("18.000"), "2 damaged"))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].varianceQuantity").value(-2.0));

        // Recording count must NOT modify stock yet
        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(wh1Id)))
                .andExpect(jsonPath("$.data.onHand").value(20.0));

        mockMvc.perform(post("/api/v1/stocktakes/{id}/complete", stId).header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk());

        // Generate adjustment request
        MvcResult adjRes = mockMvc.perform(post("/api/v1/stocktakes/{id}/request-adjustment", stId)
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.items[0].quantityDelta").value(-2.0))
                .andReturn();
        Long adjId = objectMapper.readTree(adjRes.getResponse().getContentAsString()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/v1/adjustments/{id}/submit", adjId).header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk());

        // Manager approves & warehouse manager confirms -> stock drops to 18
        mockMvc.perform(post("/api/v1/adjustments/{id}/approve", adjId).header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/adjustments/{id}/confirm", adjId).header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        // Confirming twice -> 409
        mockMvc.perform(post("/api/v1/adjustments/{id}/confirm", adjId).header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(wh1Id)))
                .andExpect(jsonPath("$.data.onHand").value(18.0));
    }

    @Test
    void stockTransferInTransitAndPartialReceiving_workCorrectly() throws Exception {
        // Same warehouse -> 422
        mockMvc.perform(post("/api/v1/transfers")
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateStockTransferRequest(
                                wh1Id, wh1Id, null,
                                List.of(new CreateStockTransferRequest.TransferItemInput(productId, null, null, null, new BigDecimal("5.000")))
                        ))))
                .andExpect(status().isUnprocessableEntity());

        MvcResult trfRes = mockMvc.perform(post("/api/v1/transfers")
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateStockTransferRequest(
                                wh1Id, wh2Id, "Rebalance stock",
                                List.of(new CreateStockTransferRequest.TransferItemInput(productId, null, null, null, new BigDecimal("8.000")))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode trfData = objectMapper.readTree(trfRes.getResponse().getContentAsString()).get("data");
        Long trfId = trfData.get("id").asLong();
        Long trfItemId = trfData.get("items").get(0).get("id").asLong();

        mockMvc.perform(post("/api/v1/transfers/{id}/submit", trfId).header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/transfers/{id}/approve", trfId).header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/transfers/{id}/dispatch", trfId).header("Authorization", "Bearer " + whManagerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_TRANSIT"));

        // Source onHand = 12, Dest onHand = 0, Dest inTransit = 8
        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(wh1Id)))
                .andExpect(jsonPath("$.data.onHand").value(12.0));

        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(wh2Id)))
                .andExpect(jsonPath("$.data.onHand").value(0.0))
                .andExpect(jsonPath("$.data.inTransit").value(8.0));

        // Partial receive 1: 5 good units
        mockMvc.perform(post("/api/v1/transfers/{id}/receive", trfId)
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReceiveStockTransferRequest(
                                List.of(new ReceiveStockTransferRequest.ReceiveItemInput(trfItemId, null, new BigDecimal("5.000"), BigDecimal.ZERO))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PARTIALLY_RECEIVED"));

        // Partial receive 2: 2 good + 1 damaged -> RECEIVED
        mockMvc.perform(post("/api/v1/transfers/{id}/receive", trfId)
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReceiveStockTransferRequest(
                                List.of(new ReceiveStockTransferRequest.ReceiveItemInput(trfItemId, null, new BigDecimal("2.000"), new BigDecimal("1.000")))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RECEIVED"));

        // Duplicate receive -> 409
        mockMvc.perform(post("/api/v1/transfers/{id}/receive", trfId)
                        .header("Authorization", "Bearer " + whManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReceiveStockTransferRequest(
                                List.of(new ReceiveStockTransferRequest.ReceiveItemInput(trfItemId, null, new BigDecimal("1.000"), BigDecimal.ZERO))
                        ))))
                .andExpect(status().isConflict());

        // Dest onHand = 7, inTransit = 0
        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(wh2Id)))
                .andExpect(jsonPath("$.data.onHand").value(7.0))
                .andExpect(jsonPath("$.data.inTransit").value(0.0));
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
