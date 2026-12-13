package com.iscms.backend.masterdata.common;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;

public interface MasterDataQueryService {

    ProductSummary getActiveProduct(Long productId);

    ProductSummary getProduct(Long productId);

    Map<Long, ProductSummary> getProductsByIds(Collection<Long> productIds);

    SupplierSummary getActiveSupplier(Long supplierId);

    SupplierSummary getSupplier(Long supplierId);

    CustomerSummary getActiveCustomer(Long customerId);

    CustomerSummary getCustomer(Long customerId);

    long countActiveProducts();

    record ProductSummary(
            Long id,
            String sku,
            String name,
            Long categoryId,
            Long unitId,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice,
            BigDecimal minStockLevel,
            boolean trackExpiry,
            RecordStatus status
    ) {}

    record SupplierSummary(Long id, String code, String name, RecordStatus status) {}

    record CustomerSummary(Long id, String code, String name, RecordStatus status) {}
}
