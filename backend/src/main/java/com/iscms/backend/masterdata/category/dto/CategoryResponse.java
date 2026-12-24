package com.iscms.backend.masterdata.category.dto;

import com.iscms.backend.masterdata.common.RecordStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record CategoryResponse(
        @Schema(example = "1")
        Long id,
        @Schema(example = "ELEC")
        String code,
        @Schema(example = "Electronics")
        String name,
        String description,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {}
