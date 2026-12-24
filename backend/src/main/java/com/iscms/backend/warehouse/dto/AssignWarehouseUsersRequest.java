package com.iscms.backend.warehouse.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record AssignWarehouseUsersRequest(
        @NotNull(message = "userIds must not be null")
        Set<Long> userIds
) {}
