package com.iscms.backend.common.exception;

public class ConflictException extends AppException {
    public ConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
