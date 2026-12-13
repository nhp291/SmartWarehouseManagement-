package com.iscms.backend.warehouse.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateWarehouseLocationRequest(
        @Schema(example = "A-01-01")
        @NotBlank(message = "Location code is required")
        @Size(max = 50)
        @Pattern(regexp = "^[A-Z0-9_-]+$", message = "Code must be uppercase alphanumeric with underscores or hyphens")
        String code,

        @Schema(example = "Zone A Rack 1 Bin 1")
        @NotBlank(message = "Location name is required")
        @Size(max = 150)
        String name,

        @Size(max = 50)
        String zone,
        @Size(max = 50)
        String aisle,
        @Size(max = 50)
        String rack,
        @Size(max = 50)
        String bin
) {}
