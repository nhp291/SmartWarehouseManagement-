package com.iscms.backend.purchase.order.dto;

import com.iscms.backend.purchase.order.entity.PurchaseOrderStatus;

import java.time.Instant;

public record PurchaseOrderHistoryResponse(
        Long id,
        PurchaseOrderStatus fromStatus,
        PurchaseOrderStatus toStatus,
        String action,
        String actorUsername,
        String comment,
        Instant actedAt
) {}
