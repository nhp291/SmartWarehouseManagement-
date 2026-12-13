package com.iscms.backend.masterdata.unit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUnitRequest(
        @Schema(example = "PCS")
        @NotBlank(message = "Unit code is required")
        @Size(max = 30)
        @Pattern(regexp = "^[A-Z0-9_-]+$", message = "Code must be uppercase alphanumeric with underscores or hyphens")
        String code,

        @Schema(example = "Piece")
        @NotBlank(message = "Unit name is required")
        @Size(max = 100)
        String name,

        @Size(max = 255)
        String description
) {}
