package com.iscms.backend.masterdata.unit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateUnitRequest(
        @Schema(example = "Pieces")
        @NotBlank(message = "Unit name is required")
        @Size(max = 100)
        String name,

        @Size(max = 255)
        String description
) {}
