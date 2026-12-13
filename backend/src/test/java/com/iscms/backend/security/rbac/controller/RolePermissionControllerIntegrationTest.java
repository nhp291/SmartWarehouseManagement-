package com.iscms.backend.security.rbac.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.rbac.dto.AssignRolePermissionsRequest;
import com.iscms.backend.security.rbac.dto.CreateRoleRequest;
import com.iscms.backend.security.rbac.dto.UpdateRoleRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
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
class RolePermissionControllerIntegrationTest {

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
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("testadmin", "TestAdmin@123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    @Test
    void roleCrudPermissionsAndDeleteConstraints_workCorrectly() throws Exception {
        mockMvc.perform(get("/api/v1/permissions")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        MvcResult createRes = mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateRoleRequest(
                                "CUSTOM_AUDITOR",
                                "Custom Auditor",
                                "Reads users and roles",
                                Set.of("USER_READ")
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("CUSTOM_AUDITOR"))
                .andReturn();

        Long roleId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        mockMvc.perform(put("/api/v1/roles/{id}", roleId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateRoleRequest(
                                "Custom Security Auditor",
                                "Updated desc"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Custom Security Auditor"));

        mockMvc.perform(put("/api/v1/roles/{id}/permissions", roleId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignRolePermissionsRequest(
                                Set.of("USER_READ", "ROLE_READ")
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.permissions.length()").value(2));

        // Assign role to a user -> deleting must fail with 409
        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserRequest(
                                "auditor01",
                                "auditor01@iscms.local",
                                "Audit@1234",
                                "Auditor",
                                null,
                                Set.of("CUSTOM_AUDITOR")
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/v1/roles/{id}", roleId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_CONFLICT"));

        // System role ADMIN cannot be deleted -> 422, and exactly 7 system roles exist
        JsonNode rolesList = objectMapper.readTree(
                mockMvc.perform(get("/api/v1/roles").header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.length()").value(8))
                        .andReturn().getResponse().getContentAsString()
        ).get("data");

        Long adminRoleId = null;
        for (JsonNode r : rolesList) {
            if ("ADMIN".equals(r.get("code").asText())) {
                adminRoleId = r.get("id").asLong();
                break;
            }
        }

        mockMvc.perform(delete("/api/v1/roles/{id}", adminRoleId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ERR_BUSINESS_RULE"));
    }
}
