package com.iscms.backend.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.product.dto.CreateProductRequest;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
import com.iscms.backend.security.auth.dto.LoginRequest;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFlywayConfig.class)
class InventoryTransactionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;
    @Autowired
    private InventoryTransactionService inventoryTransactionService;

    private String adminToken;
    private Long productId;
    private Long warehouseId;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        adminToken = login("testadmin", "TestAdmin@123").get("accessToken").asText();

        Long catId = postAndExtractId("/api/v1/categories", new CreateCategoryRequest("CAT-INV", "Hardware", null));
        Long unitId = postAndExtractId("/api/v1/units", new CreateUnitRequest("PCS", "Piece", null));
        productId = postAndExtractId("/api/v1/products", new CreateProductRequest(
                "SKU-INV-01", "SSD 1TB", null, null, catId, unitId,
                new BigDecimal("100.00"), new BigDecimal("150.00"), new BigDecimal("5.000"), true
        ));
        warehouseId = postAndExtractId("/api/v1/warehouses", new CreateWarehouseRequest("WH-INV-01", "Central WH", "HCMC", null));
    }

    @Test
    void inboundOutboundIdempotencyValuationAndExpiry_workCorrectly() throws Exception {
        inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                productId, warehouseId, null, "LOT-A", LocalDate.now().plusDays(10),
                new BigDecimal("20.000"), new BigDecimal("100.00"),
                "GOODS_RECEIPT", 101L, 1001L, "GR-001", "Initial receipt", "testadmin"
        ));

        // Duplicate idempotency -> 409 ConflictException
        assertThatThrownBy(() -> inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                productId, warehouseId, null, "LOT-A", LocalDate.now().plusDays(10),
                new BigDecimal("20.000"), new BigDecimal("100.00"),
                "GOODS_RECEIPT", 101L, 1001L, "GR-001", "Dup receipt", "testadmin"
        ))).isInstanceOf(ConflictException.class);

        // Exceeding stock -> BusinessException
        assertThatThrownBy(() -> inventoryTransactionService.recordOutbound(new InventoryTransactionService.OutboundCommand(
                productId, warehouseId, null, null, new BigDecimal("25.000"), false,
                "GOODS_ISSUE", 201L, 2001L, "GI-001", "Over issue", "testadmin"
        ))).isInstanceOf(BusinessException.class);

        // Product with stock cannot be deleted -> 409
        mockMvc.perform(delete("/api/v1/products/{id}", productId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Expiring within 15 days + valuation + movements API
        mockMvc.perform(get("/api/v1/inventory/expiring")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("days", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/v1/inventory/valuation")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalValuation").value(2000.0));

        mockMvc.perform(get("/api/v1/inventory/movements")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void concurrentOutboundTransactions_preventNegativeStock() throws Exception {
        inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                productId, warehouseId, null, "", null,
                new BigDecimal("10.000"), new BigDecimal("100.00"),
                "GOODS_RECEIPT", 102L, 1002L, "GR-002", "Stock for concurrency", "testadmin"
        ));

        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final long refId = 300L + i;
            final long lineId = 3000L + i;
            futures.add(pool.submit(() -> {
                startGate.await();
                try {
                    inventoryTransactionService.recordOutbound(new InventoryTransactionService.OutboundCommand(
                            productId, warehouseId, null, null, new BigDecimal("7.000"), false,
                            "GOODS_ISSUE", refId, lineId, "GI-" + refId, "Concurrent issue", "testadmin"
                    ));
                    return true;
                } catch (BusinessException ex) {
                    return false;
                }
            }));
        }

        startGate.countDown();
        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (Boolean.TRUE.equals(f.get())) {
                successes++;
            }
        }
        pool.shutdown();

        // Only 1 of the two 7-unit outbound calls can succeed out of 10 on hand
        assertThat(successes).isEqualTo(1);

        mockMvc.perform(get("/api/v1/inventory/availability")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(warehouseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onHand").value(3.0))
                .andExpect(jsonPath("$.data.available").value(3.0));
    }

    private Long postAndExtractId(String uri, Object payload) throws Exception {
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
