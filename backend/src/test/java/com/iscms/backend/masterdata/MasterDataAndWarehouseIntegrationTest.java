package com.iscms.backend.masterdata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.common.RecordStatus;
import com.iscms.backend.masterdata.customer.dto.CreateCustomerRequest;
import com.iscms.backend.masterdata.product.dto.CreateProductRequest;
import com.iscms.backend.masterdata.product.dto.UpdateStatusRequest;
import com.iscms.backend.masterdata.supplier.dto.CreateSupplierRequest;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.support.TestDatabaseCleaner;
import com.iscms.backend.support.TestFlywayConfig;
import com.iscms.backend.warehouse.dto.AssignWarehouseUsersRequest;
import com.iscms.backend.warehouse.dto.CreateWarehouseLocationRequest;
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
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFlywayConfig.class)
class MasterDataAndWarehouseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        adminToken = login("testadmin", "TestAdmin@123").get("accessToken").asText();
    }

    @Test
    void masterDataCrudReferentialIntegrityAndDuplicateSku_workCorrectly() throws Exception {
        Long catId = postAndExtractId("/api/v1/categories", new CreateCategoryRequest("ELEC", "Electronics", "Tech items"));
        Long unitId = postAndExtractId("/api/v1/units", new CreateUnitRequest("PCS", "Piece", "Single unit"));
        Long prodId = postAndExtractId("/api/v1/products", new CreateProductRequest(
                "SKU-001", "Barcode Scanner", "Wireless 2D scanner", null,
                catId, unitId, new BigDecimal("500.00"), new BigDecimal("750.00"), new BigDecimal("10.000"), false
        ));

        // Duplicate SKU -> 409
        mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateProductRequest(
                                "SKU-001", "Dup", null, null,
                                catId, unitId, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ONE, false
                        ))))
                .andExpect(status().isConflict());

        // Cannot delete referenced category or unit -> 409
        mockMvc.perform(delete("/api/v1/categories/{id}", catId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/units/{id}", unitId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Filter & deactivate product
        mockMvc.perform(get("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "Scanner")
                        .param("categoryId", String.valueOf(catId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        mockMvc.perform(patch("/api/v1/products/{id}/status", prodId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateStatusRequest(RecordStatus.INACTIVE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        // Supplier & Customer CRUD
        postAndExtractId("/api/v1/suppliers", new CreateSupplierRequest(
                "SUP-01", "Global Supply Co", "Mr. A", "0901112223", "sup@iscms.local", "HCMC"
        ));
        postAndExtractId("/api/v1/customers", new CreateCustomerRequest(
                "CUST-01", "Mega Retail", "Ms. B", "0904445556", "cust@iscms.local", "Hanoi"
        ));
    }

    @Test
    void warehouseLocationsAndStaffScopeRestriction_workCorrectly() throws Exception {
        Long wh1 = postAndExtractId("/api/v1/warehouses", new CreateWarehouseRequest("WH-01", "Main WH", "District 1", null));
        Long wh2 = postAndExtractId("/api/v1/warehouses", new CreateWarehouseRequest("WH-02", "Backup WH", "District 7", null));

        mockMvc.perform(post("/api/v1/warehouses/{id}/locations", wh1)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateWarehouseLocationRequest(
                                "A-01-01", "Rack A1", "A", "01", "01", "01"
                        ))))
                .andExpect(status().isCreated());

        // Cannot delete warehouse with locations -> 409
        mockMvc.perform(delete("/api/v1/warehouses/{id}", wh1)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Create warehouse staff user and scope strictly to WH-01
        Long staffId = postAndExtractId("/api/v1/users", new CreateUserRequest(
                "whstaff01", "whstaff01@iscms.local", "Staff@123", "WH Staff", null, Set.of("WAREHOUSE_STAFF")
        ));

        mockMvc.perform(put("/api/v1/warehouses/{id}/users", wh1)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignWarehouseUsersRequest(Set.of(staffId)))))
                .andExpect(status().isOk());

        String staffToken = login("whstaff01", "Staff@123").get("accessToken").asText();

        // Staff can view WH-01 but gets 403 on WH-02
        mockMvc.perform(get("/api/v1/warehouses/{id}", wh1)
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/warehouses/{id}", wh2)
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());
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
