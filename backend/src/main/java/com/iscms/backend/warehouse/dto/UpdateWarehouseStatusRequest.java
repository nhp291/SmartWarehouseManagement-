package com.iscms.backend.warehouse.dto;

import com.iscms.backend.warehouse.entity.WarehouseStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateWarehouseStatusRequest(
        @NotNull(message = "Status is required")
        WarehouseStatus status
) {}
