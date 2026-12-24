package com.iscms.backend.purchase.order.dto;

import jakarta.validation.constraints.Size;

public record RejectPurchaseOrderRequest(
        @Size(max = 500)
        String reason
) {}
