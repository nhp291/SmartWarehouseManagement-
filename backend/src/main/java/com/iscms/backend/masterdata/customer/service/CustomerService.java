package com.iscms.backend.masterdata.customer.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.masterdata.common.CustomerUsageChecker;
import com.iscms.backend.masterdata.common.RecordStatus;
import com.iscms.backend.masterdata.customer.dto.CreateCustomerRequest;
import com.iscms.backend.masterdata.customer.dto.CustomerResponse;
import com.iscms.backend.masterdata.customer.dto.UpdateCustomerRequest;
import com.iscms.backend.masterdata.customer.entity.Customer;
import com.iscms.backend.masterdata.customer.mapper.CustomerMapper;
import com.iscms.backend.masterdata.customer.repository.CustomerRepository;
import com.iscms.backend.masterdata.product.dto.UpdateStatusRequest;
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
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;
    private final List<CustomerUsageChecker> usageCheckers;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> list(String keyword, RecordStatus status, Pageable pageable) {
        Specification<Customer> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                String p = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), p),
                        cb.like(cb.lower(root.get("name")), p),
                        cb.like(cb.lower(root.get("email")), p)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<CustomerResponse> page = customerRepository.findAll(spec, pageable).map(customerMapper::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(Long id) {
        Customer c = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + id));
        return customerMapper.toResponse(c);
    }

    @Transactional
    public CustomerResponse create(CreateCustomerRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (customerRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Customer code '" + code + "' already exists");
        }
        Customer c = new Customer();
        c.setCode(code);
        c.setName(request.name().trim());
        c.setContactName(trimToNull(request.contactName()));
        c.setPhone(trimToNull(request.phone()));
        c.setEmail(trimToNull(request.email()));
        c.setAddress(trimToNull(request.address()));
        c.setStatus(RecordStatus.ACTIVE);
        Customer saved = customerRepository.save(c);

        publishAudit(AuditEventType.CUSTOMER_CREATE, saved.getId(), "Created customer '" + saved.getCode() + "'");
        return customerMapper.toResponse(saved);
    }

    @Transactional
    public CustomerResponse update(Long id, UpdateCustomerRequest request) {
        Customer c = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + id));
        c.setName(request.name().trim());
        c.setContactName(trimToNull(request.contactName()));
        c.setPhone(trimToNull(request.phone()));
        c.setEmail(trimToNull(request.email()));
        c.setAddress(trimToNull(request.address()));
        Customer saved = customerRepository.save(c);

        publishAudit(AuditEventType.CUSTOMER_UPDATE, saved.getId(), "Updated customer '" + saved.getCode() + "'");
        return customerMapper.toResponse(saved);
    }

    @Transactional
    public CustomerResponse updateStatus(Long id, UpdateStatusRequest request) {
        Customer c = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + id));
        c.setStatus(request.status());
        Customer saved = customerRepository.save(c);
        publishAudit(AuditEventType.CUSTOMER_STATUS_CHANGE, saved.getId(),
                "Changed customer '" + saved.getCode() + "' status to " + request.status());
        return customerMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Customer c = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + id));
        if (usageCheckers.stream().anyMatch(ch -> ch.isCustomerReferenced(id))) {
            throw new ConflictException("Customer '" + c.getCode() + "' has sales order history; set status to INACTIVE instead");
        }
        customerRepository.delete(c);
        publishAudit(AuditEventType.CUSTOMER_DELETE, id, "Deleted customer '" + c.getCode() + "'");
    }

    private String trimToNull(String val) {
        return StringUtils.hasText(val) ? val.trim() : null;
    }

    private void publishAudit(AuditEventType type, Long id, String detail) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "system";
        eventPublisher.publishEvent(AuditEvent.success(type, null, username, "CUSTOMER", String.valueOf(id), detail));
    }
}
