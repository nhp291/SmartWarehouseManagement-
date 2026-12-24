package com.iscms.backend.masterdata.product.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.masterdata.category.entity.Category;
import com.iscms.backend.masterdata.category.repository.CategoryRepository;
import com.iscms.backend.masterdata.common.ProductUsageChecker;
import com.iscms.backend.masterdata.common.RecordStatus;
import com.iscms.backend.masterdata.product.dto.CreateProductRequest;
import com.iscms.backend.masterdata.product.dto.ProductResponse;
import com.iscms.backend.masterdata.product.dto.UpdateProductRequest;
import com.iscms.backend.masterdata.product.dto.UpdateStatusRequest;
import com.iscms.backend.masterdata.product.entity.Product;
import com.iscms.backend.masterdata.product.repository.ProductRepository;
import com.iscms.backend.masterdata.unit.entity.Unit;
import com.iscms.backend.masterdata.unit.repository.UnitRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final UnitRepository unitRepository;
    private final List<ProductUsageChecker> usageCheckers;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(
            String keyword,
            Long categoryId,
            RecordStatus status,
            Pageable pageable
    ) {
        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                String p = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("sku")), p),
                        cb.like(cb.lower(root.get("name")), p)
                ));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("categoryId"), categoryId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Product> page = productRepository.findAll(spec, pageable);
        Set<Long> catIds = page.getContent().stream().map(Product::getCategoryId).collect(Collectors.toSet());
        Set<Long> unitIds = page.getContent().stream().map(Product::getUnitId).collect(Collectors.toSet());

        Map<Long, String> catNames = categoryRepository.findAllById(catIds).stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));
        Map<Long, String> unitCodes = unitRepository.findAllById(unitIds).stream()
                .collect(Collectors.toMap(Unit::getId, Unit::getCode));

        Page<ProductResponse> mapped = page.map(p -> toResponse(p, catNames.get(p.getCategoryId()), unitCodes.get(p.getUnitId())));
        return PageResponse.from(mapped);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        String catName = categoryRepository.findById(p.getCategoryId()).map(Category::getName).orElse(null);
        String unitCode = unitRepository.findById(p.getUnitId()).map(Unit::getCode).orElse(null);
        return toResponse(p, catName, unitCode);
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        String sku = request.sku().trim().toUpperCase(Locale.ROOT);
        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw new ConflictException("Product SKU '" + sku + "' already exists");
        }
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));
        Unit unit = unitRepository.findById(request.unitId())
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found with id: " + request.unitId()));

        Product product = new Product();
        product.setSku(sku);
        product.setName(request.name().trim());
        product.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        product.setImageUrl(StringUtils.hasText(request.imageUrl()) ? request.imageUrl().trim() : null);
        product.setCategoryId(category.getId());
        product.setUnitId(unit.getId());
        product.setPurchasePrice(request.purchasePrice());
        product.setSellingPrice(request.sellingPrice());
        product.setMinStockLevel(request.minStockLevel());
        product.setTrackExpiry(request.trackExpiry());
        product.setStatus(RecordStatus.ACTIVE);

        Product saved = productRepository.save(product);
        publishAudit(AuditEventType.PRODUCT_CREATE, saved.getId(), "Created product '" + saved.getSku() + "'");
        return toResponse(saved, category.getName(), unit.getCode());
    }

    @Transactional
    public ProductResponse update(Long id, UpdateProductRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));
        Unit unit = unitRepository.findById(request.unitId())
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found with id: " + request.unitId()));

        product.setName(request.name().trim());
        product.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        product.setImageUrl(StringUtils.hasText(request.imageUrl()) ? request.imageUrl().trim() : null);
        product.setCategoryId(category.getId());
        product.setUnitId(unit.getId());
        product.setPurchasePrice(request.purchasePrice());
        product.setSellingPrice(request.sellingPrice());
        product.setMinStockLevel(request.minStockLevel());
        product.setTrackExpiry(request.trackExpiry());

        Product saved = productRepository.save(product);
        publishAudit(AuditEventType.PRODUCT_UPDATE, saved.getId(), "Updated product '" + saved.getSku() + "'");
        return toResponse(saved, category.getName(), unit.getCode());
    }

    @Transactional
    public ProductResponse updateStatus(Long id, UpdateStatusRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        product.setStatus(request.status());
        Product saved = productRepository.save(product);
        publishAudit(AuditEventType.PRODUCT_STATUS_CHANGE, saved.getId(),
                "Changed status of product '" + saved.getSku() + "' to " + request.status());
        String catName = categoryRepository.findById(saved.getCategoryId()).map(Category::getName).orElse(null);
        String unitCode = unitRepository.findById(saved.getUnitId()).map(Unit::getCode).orElse(null);
        return toResponse(saved, catName, unitCode);
    }

    @Transactional
    public void delete(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        boolean referenced = usageCheckers.stream().anyMatch(checker -> checker.isProductReferenced(id));
        if (referenced) {
            throw new ConflictException(
                    "Product '" + product.getSku() + "' has inventory or transaction history; set status to INACTIVE instead"
            );
        }
        productRepository.delete(product);
        publishAudit(AuditEventType.PRODUCT_DELETE, id, "Deleted product '" + product.getSku() + "'");
    }

    private ProductResponse toResponse(Product p, String categoryName, String unitCode) {
        return new ProductResponse(
                p.getId(),
                p.getSku(),
                p.getName(),
                p.getDescription(),
                p.getImageUrl(),
                p.getCategoryId(),
                categoryName,
                p.getUnitId(),
                unitCode,
                p.getPurchasePrice(),
                p.getSellingPrice(),
                p.getMinStockLevel(),
                p.isTrackExpiry(),
                p.getStatus(),
                p.getCreatedAt(),
                p.getUpdatedAt(),
                p.getVersion()
        );
    }

    private void publishAudit(AuditEventType type, Long id, String detail) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "system";
        eventPublisher.publishEvent(AuditEvent.success(type, null, username, "PRODUCT", String.valueOf(id), detail));
    }
}
