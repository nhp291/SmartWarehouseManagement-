package com.iscms.backend.warehouse.service;

public interface WarehouseUsageChecker {
    boolean isWarehouseInUse(Long warehouseId);
    boolean isLocationInUse(Long locationId);
}
