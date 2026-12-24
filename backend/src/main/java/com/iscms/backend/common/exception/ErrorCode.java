package com.iscms.backend.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "ERR_VALIDATION", "Validation failed"),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "ERR_INVALID_REQUEST", "Malformed or invalid request"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "ERR_UNAUTHORIZED", "Authentication is required"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "ERR_INVALID_CREDENTIALS", "Invalid username/email or password"),
    ACCOUNT_LOCKED(HttpStatus.LOCKED, "ERR_ACCOUNT_LOCKED", "Account is temporarily locked or disabled"),
    TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "ERR_TOKEN_INVALID", "Token is invalid or expired"),
    TOKEN_REUSE_DETECTED(HttpStatus.UNAUTHORIZED, "ERR_TOKEN_REUSE", "Refresh token reuse detected; all sessions revoked"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "ERR_FORBIDDEN", "You do not have permission to perform this action"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "ERR_NOT_FOUND", "Requested resource was not found"),
    CONFLICT(HttpStatus.CONFLICT, "ERR_CONFLICT", "Resource already exists or conflicts with existing state"),
    OPTIMISTIC_LOCK_CONFLICT(HttpStatus.CONFLICT, "ERR_OPTIMISTIC_LOCK", "Resource was modified concurrently; please retry"),
    BUSINESS_RULE_VIOLATION(HttpStatus.UNPROCESSABLE_ENTITY, "ERR_BUSINESS_RULE", "Business rule violation"),
    AI_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "ERR_AI_UNAVAILABLE", "AI service is currently unavailable"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_INTERNAL", "An unexpected internal error occurred");

    private final HttpStatus httpStatus;
    private final String code;
    private final String defaultMessage;

    ErrorCode(HttpStatus httpStatus, String code, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
