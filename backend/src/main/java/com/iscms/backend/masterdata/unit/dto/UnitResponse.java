package com.iscms.backend.masterdata.unit.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record UnitResponse(
        @Schema(example = "1")
        Long id,
        @Schema(example = "PCS")
        String code,
        @Schema(example = "Piece")
        String name,
        String description,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {}
