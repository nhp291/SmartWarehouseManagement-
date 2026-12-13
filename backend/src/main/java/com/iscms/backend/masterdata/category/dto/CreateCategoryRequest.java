package com.iscms.backend.masterdata.category.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(
        @Schema(example = "ELEC")
        @NotBlank(message = "Category code is required")
        @Size(max = 50)
        @Pattern(regexp = "^[A-Z0-9_-]+$", message = "Code must be uppercase alphanumeric with underscores or hyphens")
        String code,

        @Schema(example = "Electronics")
        @NotBlank(message = "Category name is required")
        @Size(max = 150)
        String name,

        @Size(max = 500)
        String description
) {}
