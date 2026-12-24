package com.iscms.backend.warehouse.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateWarehouseRequest(
        @Schema(example = "WH-HCM-01")
        @NotBlank(message = "Warehouse code is required")
        @Size(max = 50)
        @Pattern(regexp = "^[A-Z0-9_-]+$", message = "Code must be uppercase alphanumeric with underscores or hyphens")
        String code,

        @Schema(example = "Ho Chi Minh Main Warehouse")
        @NotBlank(message = "Warehouse name is required")
        @Size(max = 150)
        String name,

        @Size(max = 500)
        String address,

        Long managerUserId
) {}
