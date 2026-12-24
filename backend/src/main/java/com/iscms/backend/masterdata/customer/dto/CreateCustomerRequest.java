package com.iscms.backend.masterdata.customer.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCustomerRequest(
        @Schema(example = "CUST-001")
        @NotBlank(message = "Customer code is required")
        @Size(max = 50)
        @Pattern(regexp = "^[A-Z0-9_-]+$", message = "Code must be uppercase alphanumeric with underscores or hyphens")
        String code,

        @Schema(example = "Retail Mart VN")
        @NotBlank(message = "Customer name is required")
        @Size(max = 200)
        String name,

        @Size(max = 150)
        String contactName,

        @Size(max = 30)
        String phone,

        @Email(message = "Email must be valid")
        @Size(max = 150)
        String email,

        @Size(max = 500)
        String address
) {}
