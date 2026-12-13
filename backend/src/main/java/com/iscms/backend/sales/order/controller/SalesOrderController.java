package com.iscms.backend.sales.order.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.sales.order.dto.CreateSalesOrderRequest;
import com.iscms.backend.sales.order.dto.RejectSalesOrderRequest;
import com.iscms.backend.sales.order.dto.SalesOrderResponse;
import com.iscms.backend.sales.order.entity.SalesOrderStatus;
import com.iscms.backend.sales.order.service.SalesOrderService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Sales Management", description = "Sales Orders CRUD, stock reservation on approval, maker-checker workflow")
public class SalesOrderController {

    private final SalesOrderService salesOrderService;

    @GetMapping("/sales")
    @PreAuthorize("hasAuthority('SALES_READ')")
    @Operation(summary = "List sales orders with search, filters, and pagination")
    public ResponseEntity<ApiResponse<PageResponse<SalesOrderResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) SalesOrderStatus status,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                salesOrderService.list(keyword, customerId, warehouseId, status, actor, pageable)
        ));
    }

    @GetMapping("/customers/{customerId}/sales-orders")
    @PreAuthorize("hasAuthority('CUSTOMER_READ') and hasAuthority('SALES_READ')")
    @Operation(summary = "View sales order history for a customer")
    public ResponseEntity<ApiResponse<PageResponse<SalesOrderResponse>>> listByCustomer(
            @PathVariable Long customerId,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                salesOrderService.list(null, customerId, null, null, actor, pageable)
        ));
    }

    @GetMapping("/sales/{id}")
    @PreAuthorize("hasAuthority('SALES_READ')")
    @Operation(summary = "Get sales order details")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(salesOrderService.get(id, actor)));
    }

    @PostMapping("/sales")
    @PreAuthorize("hasAuthority('SALES_CREATE')")
    @Operation(summary = "Create draft sales order")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> create(
            @Valid @RequestBody CreateSalesOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Sales order created", salesOrderService.create(request, actor)));
    }

    @PutMapping("/sales/{id}")
    @PreAuthorize("hasAuthority('SALES_CREATE')")
    @Operation(summary = "Update draft sales order")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody CreateSalesOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Sales order updated", salesOrderService.update(id, request, actor)));
    }

    @PostMapping("/sales/{id}/submit")
    @PreAuthorize("hasAuthority('SALES_SUBMIT')")
    @Operation(summary = "Submit draft sales order after verifying stock availability")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Sales order submitted", salesOrderService.submit(id, actor)));
    }

    @PostMapping("/sales/{id}/approve")
    @PreAuthorize("hasAuthority('SALES_APPROVE')")
    @Operation(summary = "Approve pending sales order and reserve stock (maker-checker enforced)")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> approve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Sales order approved", salesOrderService.approve(id, actor)));
    }

    @PostMapping("/sales/{id}/reject")
    @PreAuthorize("hasAuthority('SALES_APPROVE')")
    @Operation(summary = "Reject pending sales order (maker-checker enforced)")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> reject(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid RejectSalesOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Sales order rejected", salesOrderService.reject(id, request, actor)));
    }

    @PostMapping("/sales/{id}/cancel")
    @PreAuthorize("hasAuthority('SALES_CANCEL')")
    @Operation(summary = "Cancel sales order and release reserved stock if unissued")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Sales order cancelled", salesOrderService.cancel(id, actor)));
    }

    @PostMapping("/sales/{id}/complete")
    @PreAuthorize("hasAuthority('SALES_APPROVE')")
    @Operation(summary = "Mark shipped sales order as completed")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> complete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Sales order completed", salesOrderService.complete(id, actor)));
    }

    @DeleteMapping("/sales/{id}")
    @PreAuthorize("hasAuthority('SALES_CREATE')")
    @Operation(summary = "Delete draft sales order")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        salesOrderService.delete(id, actor);
        return ResponseEntity.ok(ApiResponse.ok("Sales order deleted", null));
    }
}
