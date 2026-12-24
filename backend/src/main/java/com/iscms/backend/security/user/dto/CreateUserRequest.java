package com.iscms.backend.security.user.dto;

import com.iscms.backend.security.auth.validation.ValidPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record CreateUserRequest(
        @Schema(example = "wh_staff01")
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "Username may only contain letters, digits, dots, underscores, and hyphens")
        String username,

        @Schema(example = "staff01@iscms.local")
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 150)
        String email,

        @Schema(example = "Staff@1234")
        @NotBlank(message = "Password is required")
        @ValidPassword
        String password,

        @Schema(example = "Tran Thi B")
        @NotBlank(message = "Full name is required")
        @Size(max = 150)
        String fullName,

        @Schema(example = "0909876543")
        @Size(max = 30)
        String phone,

        @Schema(example = "[\"WAREHOUSE_STAFF\"]")
        @NotEmpty(message = "At least one role code is required")
        Set<String> roleCodes
) {}
