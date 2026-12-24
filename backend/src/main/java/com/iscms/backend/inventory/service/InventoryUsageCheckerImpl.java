package com.iscms.backend.inventory.service;

import com.iscms.backend.inventory.repository.StockBalanceRepository;
import com.iscms.backend.inventory.repository.StockMovementRepository;
import com.iscms.backend.masterdata.common.ProductUsageChecker;
import com.iscms.backend.warehouse.service.WarehouseUsageChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InventoryUsageCheckerImpl implements ProductUsageChecker, WarehouseUsageChecker {

    private final StockBalanceRepository balanceRepository;
    private final StockMovementRepository movementRepository;

    @Override
    public boolean isProductReferenced(Long productId) {
        return balanceRepository.existsByProductId(productId) || movementRepository.existsByProductId(productId);
    }

    @Override
    public boolean isWarehouseInUse(Long warehouseId) {
        return balanceRepository.existsByWarehouseId(warehouseId) || movementRepository.existsByWarehouseId(warehouseId);
    }

    @Override
    public boolean isLocationInUse(Long locationId) {
        return balanceRepository.existsByLocationId(locationId) || movementRepository.existsByLocationId(locationId);
    }
}
