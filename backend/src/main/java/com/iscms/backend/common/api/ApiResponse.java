package com.iscms.backend.common.api;

import com.iscms.backend.common.web.TraceIdFilter;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

public record ApiResponse<T>(
        @Schema(example = "true")
        boolean success,
        @Schema(example = "SUCCESS")
        String code,
        @Schema(example = "Operation completed successfully")
        String message,
        T data,
        List<FieldErrorItem> errors,
        @Schema(example = "2026-12-08T16:55:00Z")
        Instant timestamp,
        @Schema(example = "a1b2c3d4e5f60718")
        String traceId
) {
    public static <T> ApiResponse<T> ok(T data) {
        return ok("Operation completed successfully", data);
    }

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(
                true,
                "SUCCESS",
                message,
                data,
                List.of(),
                Instant.now(),
                TraceIdFilter.currentTraceId()
        );
    }

    public static <T> ApiResponse<T> error(String code, String message, List<FieldErrorItem> errors) {
        return new ApiResponse<>(
                false,
                code,
                message,
                null,
                errors != null ? errors : List.of(),
                Instant.now(),
                TraceIdFilter.currentTraceId()
        );
    }
}
