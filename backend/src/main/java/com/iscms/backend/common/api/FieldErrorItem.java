package com.iscms.backend.common.api;

import io.swagger.v3.oas.annotations.media.Schema;

public record FieldErrorItem(
        @Schema(example = "email")
        String field,
        @Schema(example = "must be a well-formed email address")
        String message
) {}
