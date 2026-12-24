package com.iscms.backend.warehouse.service;

import com.iscms.backend.warehouse.entity.WarehouseStatus;

import java.util.Collection;
import java.util.Map;

public interface WarehouseQueryService {

    WarehouseSummary getActiveWarehouse(Long warehouseId);

    WarehouseSummary getWarehouse(Long warehouseId);

    Map<Long, WarehouseSummary> getWarehousesByIds(Collection<Long> warehouseIds);

    LocationSummary getActiveLocation(Long warehouseId, Long locationId);

    long countActiveWarehouses();

    record WarehouseSummary(Long id, String code, String name, WarehouseStatus status) {}

    record LocationSummary(Long id, Long warehouseId, String code, String name, WarehouseStatus status) {}
}
