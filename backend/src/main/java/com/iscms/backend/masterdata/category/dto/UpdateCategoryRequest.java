package com.iscms.backend.masterdata.category.dto;

import com.iscms.backend.masterdata.common.RecordStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCategoryRequest(
        @Schema(example = "Consumer Electronics")
        @NotBlank(message = "Category name is required")
        @Size(max = 150)
        String name,

        @Size(max = 500)
        String description,

        @NotNull(message = "Status is required")
        RecordStatus status
) {}
