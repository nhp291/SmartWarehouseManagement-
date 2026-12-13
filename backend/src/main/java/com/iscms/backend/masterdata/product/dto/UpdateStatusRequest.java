package com.iscms.backend.masterdata.product.dto;

import com.iscms.backend.masterdata.common.RecordStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(
        @NotNull(message = "Status is required")
        RecordStatus status
) {}
