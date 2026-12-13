package com.iscms.backend.masterdata.category.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.masterdata.category.dto.CategoryResponse;
import com.iscms.backend.masterdata.category.dto.CreateCategoryRequest;
import com.iscms.backend.masterdata.category.dto.UpdateCategoryRequest;
import com.iscms.backend.masterdata.category.entity.Category;
import com.iscms.backend.masterdata.category.mapper.CategoryMapper;
import com.iscms.backend.masterdata.category.repository.CategoryRepository;
import com.iscms.backend.masterdata.common.RecordStatus;
import com.iscms.backend.masterdata.product.repository.ProductRepository;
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

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CategoryMapper categoryMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<CategoryResponse> list(String keyword, RecordStatus status, Pageable pageable) {
        Specification<Category> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                String p = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), p),
                        cb.like(cb.lower(root.get("name")), p)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<CategoryResponse> page = categoryRepository.findAll(spec, pageable).map(categoryMapper::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(Long id) {
        Category cat = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
        return categoryMapper.toResponse(cat);
    }

    @Transactional
    public CategoryResponse create(CreateCategoryRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (categoryRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Category code '" + code + "' already exists");
        }
        Category cat = new Category();
        cat.setCode(code);
        cat.setName(request.name().trim());
        cat.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        cat.setStatus(RecordStatus.ACTIVE);
        Category saved = categoryRepository.save(cat);

        publishAudit(AuditEventType.CATEGORY_CREATE, saved.getId(), "Created category '" + saved.getCode() + "'");
        return categoryMapper.toResponse(saved);
    }

    @Transactional
    public CategoryResponse update(Long id, UpdateCategoryRequest request) {
        Category cat = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
        cat.setName(request.name().trim());
        cat.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        cat.setStatus(request.status());
        Category saved = categoryRepository.save(cat);

        publishAudit(AuditEventType.CATEGORY_UPDATE, saved.getId(), "Updated category '" + saved.getCode() + "'");
        return categoryMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Category cat = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
        if (productRepository.existsByCategoryId(id)) {
            throw new ConflictException("Category '" + cat.getCode() + "' is referenced by existing products");
        }
        categoryRepository.delete(cat);
        publishAudit(AuditEventType.CATEGORY_DELETE, id, "Deleted category '" + cat.getCode() + "'");
    }

    private void publishAudit(AuditEventType type, Long id, String detail) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "system";
        eventPublisher.publishEvent(AuditEvent.success(type, null, username, "CATEGORY", String.valueOf(id), detail));
    }
}
