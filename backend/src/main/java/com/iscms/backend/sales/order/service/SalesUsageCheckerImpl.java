package com.iscms.backend.sales.order.service;

import com.iscms.backend.masterdata.common.CustomerUsageChecker;
import com.iscms.backend.masterdata.common.ProductUsageChecker;
import com.iscms.backend.sales.issue.entity.GoodsIssueStatus;
import com.iscms.backend.sales.issue.repository.GoodsIssueRepository;
import com.iscms.backend.sales.order.entity.SalesOrderStatus;
import com.iscms.backend.sales.order.repository.SalesOrderRepository;
import com.iscms.backend.warehouse.service.WarehouseUsageChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SalesUsageCheckerImpl implements ProductUsageChecker, CustomerUsageChecker, WarehouseUsageChecker {

    private final SalesOrderRepository soRepository;
    private final GoodsIssueRepository issueRepository;

    @Override
    public boolean isProductReferenced(Long productId) {
        return soRepository.existsItemWithProductId(productId);
    }

    @Override
    public boolean isCustomerReferenced(Long customerId) {
        return soRepository.existsByCustomerId(customerId);
    }

    @Override
    public boolean isWarehouseInUse(Long warehouseId) {
        return soRepository.existsByWarehouseIdAndStatusIn(
                warehouseId,
                List.of(SalesOrderStatus.DRAFT, SalesOrderStatus.PENDING, SalesOrderStatus.APPROVED, SalesOrderStatus.PROCESSING)
        ) || issueRepository.existsByWarehouseIdAndStatusIn(
                warehouseId,
                List.of(GoodsIssueStatus.DRAFT, GoodsIssueStatus.PENDING)
        );
    }

    @Override
    public boolean isLocationInUse(Long locationId) {
        return issueRepository.existsItemWithLocationId(locationId);
    }
}
