package com.iscms.backend.masterdata.common;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.masterdata.customer.entity.Customer;
import com.iscms.backend.masterdata.customer.repository.CustomerRepository;
import com.iscms.backend.masterdata.product.entity.Product;
import com.iscms.backend.masterdata.product.repository.ProductRepository;
import com.iscms.backend.masterdata.supplier.entity.Supplier;
import com.iscms.backend.masterdata.supplier.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MasterDataQueryServiceImpl implements MasterDataQueryService {

    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final CustomerRepository customerRepository;

    @Override
    @Transactional(readOnly = true)
    public ProductSummary getActiveProduct(Long productId) {
        ProductSummary summary = getProduct(productId);
        if (summary.status() != RecordStatus.ACTIVE) {
            throw new BusinessException("Product '" + summary.sku() + "' is not ACTIVE");
        }
        return summary;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductSummary getProduct(Long productId) {
        Product p = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + productId));
        return toSummary(p);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ProductSummary> getProductsByIds(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, this::toSummary));
    }

    @Override
    @Transactional(readOnly = true)
    public SupplierSummary getActiveSupplier(Long supplierId) {
        SupplierSummary summary = getSupplier(supplierId);
        if (summary.status() != RecordStatus.ACTIVE) {
            throw new BusinessException("Supplier '" + summary.code() + "' is not ACTIVE");
        }
        return summary;
    }

    @Override
    @Transactional(readOnly = true)
    public SupplierSummary getSupplier(Long supplierId) {
        Supplier s = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + supplierId));
        return new SupplierSummary(s.getId(), s.getCode(), s.getName(), s.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerSummary getActiveCustomer(Long customerId) {
        CustomerSummary summary = getCustomer(customerId);
        if (summary.status() != RecordStatus.ACTIVE) {
            throw new BusinessException("Customer '" + summary.code() + "' is not ACTIVE");
        }
        return summary;
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerSummary getCustomer(Long customerId) {
        Customer c = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));
        return new CustomerSummary(c.getId(), c.getCode(), c.getName(), c.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveProducts() {
        return productRepository.count((root, q, cb) -> cb.equal(root.get("status"), RecordStatus.ACTIVE));
    }

    private ProductSummary toSummary(Product p) {
        return new ProductSummary(
                p.getId(),
                p.getSku(),
                p.getName(),
                p.getCategoryId(),
                p.getUnitId(),
                p.getPurchasePrice(),
                p.getSellingPrice(),
                p.getMinStockLevel(),
                p.isTrackExpiry(),
                p.getStatus()
        );
    }
}
