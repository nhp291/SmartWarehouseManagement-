package com.iscms.backend.warehouse.service;

import com.iscms.backend.security.auth.service.UserPrincipal;

import java.util.List;

public interface WarehouseScopeService {

    void assertCanAccessWarehouse(UserPrincipal principal, Long warehouseId);

    boolean isGlobalScopeUser(UserPrincipal principal);

    List<Long> getRestrictedWarehouseIds(UserPrincipal principal);
}
