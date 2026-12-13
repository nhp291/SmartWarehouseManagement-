package com.iscms.backend.purchase.order.service;

import com.iscms.backend.masterdata.common.ProductUsageChecker;
import com.iscms.backend.masterdata.common.SupplierUsageChecker;
import com.iscms.backend.purchase.order.entity.PurchaseOrderStatus;
import com.iscms.backend.purchase.order.repository.PurchaseOrderRepository;
import com.iscms.backend.purchase.receipt.entity.GoodsReceiptStatus;
import com.iscms.backend.purchase.receipt.repository.GoodsReceiptRepository;
import com.iscms.backend.warehouse.service.WarehouseUsageChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class PurchaseUsageCheckerImpl implements ProductUsageChecker, SupplierUsageChecker, WarehouseUsageChecker {

    private final PurchaseOrderRepository poRepository;
    private final GoodsReceiptRepository receiptRepository;

    @Override
    public boolean isProductReferenced(Long productId) {
        return poRepository.existsItemWithProductId(productId);
    }

    @Override
    public boolean isSupplierReferenced(Long supplierId) {
        return poRepository.existsBySupplierId(supplierId);
    }

    @Override
    public boolean isWarehouseInUse(Long warehouseId) {
        return poRepository.existsByWarehouseIdAndStatusIn(
                warehouseId,
                List.of(PurchaseOrderStatus.DRAFT, PurchaseOrderStatus.PENDING, PurchaseOrderStatus.APPROVED, PurchaseOrderStatus.PARTIALLY_RECEIVED)
        ) || receiptRepository.existsByWarehouseIdAndStatusIn(
                warehouseId,
                List.of(GoodsReceiptStatus.DRAFT, GoodsReceiptStatus.PENDING)
        );
    }

    @Override
    public boolean isLocationInUse(Long locationId) {
        return receiptRepository.existsItemWithLocationId(locationId);
    }
}
