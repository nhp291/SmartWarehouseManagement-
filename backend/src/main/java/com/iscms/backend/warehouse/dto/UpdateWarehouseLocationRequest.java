package com.iscms.backend.warehouse.dto;

import com.iscms.backend.warehouse.entity.WarehouseStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateWarehouseLocationRequest(
        @NotBlank(message = "Location name is required")
        @Size(max = 150)
        String name,

        @Size(max = 50)
        String zone,
        @Size(max = 50)
        String aisle,
        @Size(max = 50)
        String rack,
        @Size(max = 50)
        String bin,

        @NotNull(message = "Status is required")
        WarehouseStatus status
) {}
