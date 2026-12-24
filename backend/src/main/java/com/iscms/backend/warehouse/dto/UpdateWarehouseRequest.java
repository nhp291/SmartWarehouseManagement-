package com.iscms.backend.warehouse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateWarehouseRequest(
        @NotBlank(message = "Warehouse name is required")
        @Size(max = 150)
        String name,

        @Size(max = 500)
        String address,

        Long managerUserId
) {}
