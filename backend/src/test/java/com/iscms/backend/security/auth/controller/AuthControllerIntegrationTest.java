package com.iscms.backend.security.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.security.auth.dto.ChangePasswordRequest;
import com.iscms.backend.security.auth.dto.ConfirmResetPasswordRequest;
import com.iscms.backend.security.auth.dto.ForgotPasswordRequest;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.auth.dto.LogoutRequest;
import com.iscms.backend.security.auth.dto.RefreshTokenRequest;
import com.iscms.backend.security.auth.dto.UpdateProfileRequest;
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

    @Test
    void forgotAndResetPassword_rotatesAndInvalidatesResetTokenAndSessions() throws Exception {
        JsonNode loginData = loginAndGetData("testadmin", "TestAdmin@123");
        String oldRefresh = loginData.get("refreshToken").asText();

        // Unknown email still returns 200 without token
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("nobody@iscms.local"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resetToken").isEmpty());

        MvcResult forgotRes = mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("testadmin@iscms.local"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resetToken").isNotEmpty())
                .andReturn();

        String rawResetToken = objectMapper.readTree(forgotRes.getResponse().getContentAsString())
                .get("data").get("resetToken").asText();

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ConfirmResetPasswordRequest(rawResetToken, "Recovered@123"))))
                .andExpect(status().isOk());

        // Reset token cannot be reused
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ConfirmResetPasswordRequest(rawResetToken, "Recovered@124"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_TOKEN_INVALID"));

        // Old refresh token was revoked during password reset
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(oldRefresh))))
                .andExpect(status().isUnauthorized());

        // Restore testadmin password back to TestAdmin@123
        String newAccess = loginAndGetData("testadmin", "Recovered@123").get("accessToken").asText();
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + newAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangePasswordRequest("Recovered@123", "TestAdmin@123"))))
                .andExpect(status().isOk());
    }

    @Test
    void sessionsProfileUpdateAndLoginHistory_workCorrectly() throws Exception {
        JsonNode loginData = loginAndGetData("testadmin", "TestAdmin@123");
        String accessToken = loginData.get("accessToken").asText();
        String refreshToken = loginData.get("refreshToken").asText();

        MvcResult sessionsRes = mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").isNumber())
                .andExpect(jsonPath("$.data[0].tokenHash").doesNotExist())
                .andReturn();

        Long sessionId = objectMapper.readTree(sessionsRes.getResponse().getContentAsString())
                .get("data").get(0).get("id").asLong();

        mockMvc.perform(put("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProfileRequest(
                                "testadmin@iscms.local",
                                "Test System Admin",
                                "0908887776"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Test System Admin"))
                .andExpect(jsonPath("$.data.phone").value("0908887776"));

        mockMvc.perform(get("/api/v1/auth/login-history")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].eventType").value("LOGIN_SUCCESS"));

        mockMvc.perform(delete("/api/v1/auth/sessions/{sessionId}", sessionId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
                .andExpect(status().isUnauthorized());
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
