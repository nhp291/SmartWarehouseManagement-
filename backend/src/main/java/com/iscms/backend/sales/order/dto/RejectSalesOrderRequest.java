package com.iscms.backend.sales.order.dto;

import jakarta.validation.constraints.Size;

public record RejectSalesOrderRequest(
        @Size(max = 500)
        String reason
) {}
