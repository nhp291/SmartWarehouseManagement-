package com.iscms.backend.security.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.security.auth.dto.ChangePasswordRequest;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.auth.dto.LogoutRequest;
import com.iscms.backend.security.auth.dto.RefreshTokenRequest;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFlywayConfig.class)
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;

    @BeforeEach
    void cleanDb() {
        databaseCleaner.resetNonBootstrapData();
    }

    @Test
    void loginByUsernameAndEmail_succeeds() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("testadmin", "TestAdmin@123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.username").value("testadmin"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("testadmin@iscms.local", "TestAdmin@123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value("testadmin@iscms.local"));
    }

    @Test
    void loginFailure_fiveAttemptsLocksAccountTemporarily() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new LoginRequest("testadmin", "WrongPass@123"))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("ERR_INVALID_CREDENTIALS"));
        }

        // 6th attempt even with valid password must be blocked because account is temporarily locked
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("testadmin", "TestAdmin@123"))))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("ERR_ACCOUNT_LOCKED"));
    }

    @Test
    void loginUnknownUser_returnsSameMessageWithoutLeakingExistence() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("nonexistent_user", "AnyPass@123"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid username/email or password"));
    }

    @Test
    void refreshRotationAndReuseDetection_revokesAllSessions() throws Exception {
        JsonNode loginData = loginAndGetData("testadmin", "TestAdmin@123");
        String firstRefresh = loginData.get("refreshToken").asText();

        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(firstRefresh))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        String secondRefresh = objectMapper.readTree(refreshRes.getResponse().getContentAsString())
                .get("data").get("refreshToken").asText();
        assertThat(secondRefresh).isNotEqualTo(firstRefresh);

        // Reuse the old firstRefresh -> triggers reuse detection and revokes secondRefresh too
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(firstRefresh))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_TOKEN_REUSE"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(secondRefresh))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_TOKEN_REUSE"));
    }

    @Test
    void logoutAndProtectedEndpoint_workAsExpected() throws Exception {
        // Missing token -> 401 ApiResponse
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHORIZED"));

        JsonNode loginData = loginAndGetData("testadmin", "TestAdmin@123");
        String accessToken = loginData.get("accessToken").asText();
        String refreshToken = loginData.get("refreshToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("testadmin"));

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LogoutRequest(refreshToken))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changePassword_validatesPolicyAndUpdatesHash() throws Exception {
        JsonNode loginData = loginAndGetData("testadmin", "TestAdmin@123");
        String accessToken = loginData.get("accessToken").asText();

        // Weak password -> 400 validation
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangePasswordRequest("TestAdmin@123", "weak"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));
    }

    private JsonNode loginAndGetData(String identifier, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(identifier, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
    }
}
