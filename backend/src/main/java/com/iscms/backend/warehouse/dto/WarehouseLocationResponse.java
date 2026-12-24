package com.iscms.backend.warehouse.dto;

import com.iscms.backend.warehouse.entity.WarehouseStatus;

import java.time.Instant;

public record WarehouseLocationResponse(
        Long id,
        Long warehouseId,
        String code,
        String name,
        String zone,
        String aisle,
        String rack,
        String bin,
        WarehouseStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {}
