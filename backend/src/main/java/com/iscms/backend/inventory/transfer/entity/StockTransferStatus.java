package com.iscms.backend.inventory.transfer.entity;

public enum StockTransferStatus {
    DRAFT,
    PENDING,
    APPROVED,
    IN_TRANSIT,
    PARTIALLY_RECEIVED,
    RECEIVED,
    REJECTED,
    CANCELLED
}
