package com.iscms.backend.security.user.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.user.dto.AssignUserRolesRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.security.user.dto.ResetPasswordRequest;
import com.iscms.backend.security.user.dto.UpdateUserRequest;
import com.iscms.backend.security.user.dto.UpdateUserStatusRequest;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.support.TestDatabaseCleaner;
import com.iscms.backend.support.TestFlywayConfig;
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

import java.util.Set;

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
class UserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;

    private String adminToken;
    private Long adminId;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.resetNonBootstrapData();
        JsonNode loginData = login("testadmin", "TestAdmin@123");
        adminToken = loginData.get("accessToken").asText();
        adminId = loginData.get("user").get("id").asLong();
    }

    @Test
    void crudFilterAndPagination_workCorrectly() throws Exception {
        MvcResult createRes = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserRequest(
                                "staff01",
                                "staff01@iscms.local",
                                "Staff@1234",
                                "Staff One",
                                "0901234567",
                                Set.of("WAREHOUSE_STAFF")
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("staff01"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andReturn();

        Long userId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "staff01")
                        .param("status", "ACTIVE")
                        .param("roleCode", "WAREHOUSE_STAFF")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].username").value("staff01"))
                .andExpect(jsonPath("$.data.totalElements").value(1));

        mockMvc.perform(put("/api/v1/users/{id}", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserRequest(
                                "staff01.new@iscms.local",
                                "Staff One Updated",
                                "0909998887"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("staff01.new@iscms.local"));

        mockMvc.perform(post("/api/v1/users/{id}/reset-password", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResetPasswordRequest("NewStaff@123"))))
                .andExpect(status().isOk());
    }

    @Test
    void duplicateUsernameOrEmail_returns409_andInvalidInput_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserRequest(
                                "testadmin",
                                "other@iscms.local",
                                "Pass@1234",
                                "Dup",
                                null,
                                Set.of("INVENTORY_CLERK")
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_CONFLICT"));

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserRequest(
                                "a",
                                "not-an-email",
                                "weak",
                                "",
                                null,
                                Set.of()
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors").isNotEmpty());
    }

    @Test
    void selfLockAndLastAdminConstraints_return422() throws Exception {
        mockMvc.perform(patch("/api/v1/users/{id}/status", adminId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserStatusRequest(UserStatus.INACTIVE))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_BUSINESS_RULE"));

        mockMvc.perform(put("/api/v1/users/{id}/roles", adminId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignUserRolesRequest(Set.of("INVENTORY_CLERK")))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_BUSINESS_RULE"));
    }

    @Test
    void nonAdminWithoutPermission_receives403() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserRequest(
                                "clerk01",
                                "clerk01@iscms.local",
                                "Clerk@123",
                                "Clerk One",
                                null,
                                Set.of("INVENTORY_CLERK")
                        ))))
                .andExpect(status().isCreated());

        String clerkToken = login("clerk01", "Clerk@123").get("accessToken").asText();

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));

        mockMvc.perform(get("/actuator/info")
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isForbidden());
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
