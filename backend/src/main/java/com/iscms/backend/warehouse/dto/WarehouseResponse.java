package com.iscms.backend.warehouse.dto;

import com.iscms.backend.warehouse.entity.WarehouseStatus;

import java.time.Instant;

public record WarehouseResponse(
        Long id,
        String code,
        String name,
        String address,
        Long managerUserId,
        WarehouseStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {}
