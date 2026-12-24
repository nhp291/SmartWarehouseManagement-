package com.iscms.backend.masterdata.supplier.dto;

import com.iscms.backend.masterdata.common.RecordStatus;

import java.time.Instant;

public record SupplierResponse(
        Long id,
        String code,
        String name,
        String contactName,
        String phone,
        String email,
        String address,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {}
